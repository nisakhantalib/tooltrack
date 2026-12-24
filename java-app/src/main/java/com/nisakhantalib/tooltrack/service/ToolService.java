package com.nisakhantalib.tooltrack.service;

import com.nisakhantalib.tooltrack.dao.BaseDao;
import com.nisakhantalib.tooltrack.dao.EventDao;
import com.nisakhantalib.tooltrack.dao.ToolDao;
import com.nisakhantalib.tooltrack.dao.TransferDao;
import com.nisakhantalib.tooltrack.dao.WorkOrderDao;
import com.nisakhantalib.tooltrack.model.Base;
import com.nisakhantalib.tooltrack.model.Priority;
import com.nisakhantalib.tooltrack.model.Tool;
import com.nisakhantalib.tooltrack.model.ToolEvent;
import com.nisakhantalib.tooltrack.model.ToolStatus;
import com.nisakhantalib.tooltrack.model.Transfer;
import com.nisakhantalib.tooltrack.model.TransferStatus;
import com.nisakhantalib.tooltrack.model.WorkOrder;
import com.nisakhantalib.tooltrack.model.WorkOrderType;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The tool cycle: dispatch to a rig, return for inspection, and transfers between bases.
 * Every change is written to the tool's history (tool_event) in the same transaction.
 */
@Service
public class ToolService {
    public static final int POST_JOB_INSPECTION_DAYS = 3;

    private final ToolDao tools;
    private final BaseDao bases;
    private final TransferDao transfers;
    private final WorkOrderDao workOrders;
    private final EventDao events;
    private final Clock clock;

    public ToolService(ToolDao tools, BaseDao bases, TransferDao transfers, WorkOrderDao workOrders, EventDao events, Clock clock) {
        this.tools = tools; this.bases = bases; this.transfers = transfers;
        this.workOrders = workOrders; this.events = events; this.clock = clock;
    }

    public LocalDate today() { return LocalDate.now(clock); }

    public List<Base> bases() { return bases.findAll(); }

    public List<String> categories() { return tools.categories(); }

    public List<Tool> list(String status, String baseId, String category, String search) {
        ToolStatus s = (status == null || status.isBlank()) ? null : parse(ToolStatus.class, status, "status");
        Integer b = (baseId == null || baseId.isBlank()) ? null : parseId(baseId, "base");
        List<Tool> list = tools.find(s, b, category, search);
        LocalDate today = today();
        list.forEach(t -> t.computeForDate(today));
        return list;
    }

    public Tool get(int id) {
        Tool t = tools.findById(id).orElseThrow(() -> new NotFoundException("Tool " + id + " not found"));
        t.computeForDate(today());
        return t;
    }

    public List<ToolEvent> history(int toolId) { return events.findByTool(toolId); }

    public List<ToolEvent> recentEvents(int limit) { return events.recent(limit); }

    /** Sends an available tool to a rig. Blocked by an expired certificate, open work orders or a pending transfer. */
    @Transactional
    public Tool dispatch(int toolId, String rig, String actor) {
        Tool t = get(toolId);
        String rigName = Inputs.text(rig);
        if (rigName.isEmpty()) throw new ValidationException(Map.of("rig", "Enter the rig or platform name"));
        if (rigName.length() > 60) throw new ValidationException(Map.of("rig", "Rig name must be 60 characters or fewer"));
        if (t.getStatus() != ToolStatus.AVAILABLE) {
            throw new RuleException(t.getSerialNo() + " is " + t.getStatus().getLabel().toLowerCase() + ", so it can't be sent to a rig");
        }
        if (t.isCertExpired()) {
            throw new RuleException(t.getSerialNo() + " can't go to a rig: its certificate expired on " + t.getCertDue());
        }
        if (t.getOpenWorkOrders() > 0) {
            throw new RuleException(t.getSerialNo() + " has " + t.getOpenWorkOrders() + " open work order(s); close them first");
        }
        if (t.isPendingTransfer()) {
            throw new RuleException(t.getSerialNo() + " has a transfer waiting to ship; ship or cancel it first");
        }
        tools.updateStatus(toolId, ToolStatus.ON_JOB, rigName);
        events.insert(toolId, "DISPATCHED", "Sent to " + rigName, actor(actor));
        return get(toolId);
    }

    /** Brings a tool back from a rig. It goes into maintenance and a post-job inspection is opened automatically. */
    @Transactional
    public WorkOrder returnFromJob(int toolId, String actor) {
        Tool t = get(toolId);
        if (t.getStatus() != ToolStatus.ON_JOB) {
            throw new RuleException(t.getSerialNo() + " is not on a job");
        }
        String rig = t.getLocation() == null ? "the rig" : t.getLocation();
        tools.updateStatus(toolId, ToolStatus.IN_MAINTENANCE, null);
        events.insert(toolId, "RETURNED", "Returned from " + rig, actor(actor));

        WorkOrder w = new WorkOrder();
        w.setToolId(toolId);
        w.setType(WorkOrderType.POST_JOB_INSPECTION);
        w.setTitle("Post-job inspection after " + rig + " run");
        w.setPriority(Priority.MEDIUM);
        w.setDueDate(today().plusDays(POST_JOB_INSPECTION_DAYS));
        int id = workOrders.insert(w);
        events.insert(toolId, "WORK_ORDER", "Post-job inspection opened, due " + w.getDueDate(), "System");
        return workOrders.findById(id).orElseThrow();
    }

    public List<Transfer> transfers(String status, Integer toolId) {
        TransferStatus s = (status == null || status.isBlank()) ? null : parse(TransferStatus.class, status, "status");
        List<Transfer> list = transfers.find(s, toolId);
        list.forEach(this::markLate);
        return list;
    }

    public Transfer transfer(int id) {
        Transfer x = transfers.findById(id).orElseThrow(() -> new NotFoundException("Transfer " + id + " not found"));
        markLate(x);
        return x;
    }

    /** Requests moving an available tool to another base. */
    @Transactional
    public Transfer requestTransfer(String toolId, String toBaseId, String eta, String requestedBy, String note) {
        Map<String, String> errors = new LinkedHashMap<>();
        Integer tid = Inputs.integer(toolId, "toolId", "Choose a tool", errors);
        Integer to = Inputs.integer(toBaseId, "toBaseId", "Choose the destination base", errors);
        LocalDate etaDate = Inputs.date(eta, "eta", today(), "ETA can't be in the past", errors);
        String by = Inputs.text(requestedBy);
        if (by.isEmpty()) errors.put("requestedBy", "Choose who is requesting");
        String noteText = Inputs.text(note);
        if (noteText.length() > 255) errors.put("note", "Note must be 255 characters or fewer");
        Tool t = null;
        if (tid != null) {
            t = tools.findById(tid).orElse(null);
            if (t == null) errors.put("toolId", "Tool not found");
        }
        if (to != null && bases.findById(to).isEmpty()) errors.put("toBaseId", "Base not found");
        if (t != null && to != null && t.getBaseId() == to) errors.put("toBaseId", "The tool is already at this base");
        if (!errors.isEmpty()) throw new ValidationException(errors);

        if (t.getStatus() != ToolStatus.AVAILABLE) {
            throw new RuleException(t.getSerialNo() + " is " + t.getStatus().getLabel().toLowerCase() + "; only available tools can be transferred");
        }
        if (t.isPendingTransfer()) throw new RuleException(t.getSerialNo() + " already has a transfer waiting to ship");
        int id = transfers.insert(tid, t.getBaseId(), to, by, etaDate, noteText.isEmpty() ? null : noteText);
        Transfer x = transfer(id);
        events.insert(tid, "TRANSFER", "Transfer " + x.getReference() + " to " + x.getToBaseName() + " requested", by);
        return x;
    }

    @Transactional
    public Transfer ship(int transferId, String actor) {
        Transfer x = transfer(transferId);
        require(x, TransferStatus.SHIPPED);
        transfers.markShipped(transferId);
        tools.updateStatus(x.getToolId(), ToolStatus.IN_TRANSIT, "In transit to " + x.getToBaseName());
        events.insert(x.getToolId(), "TRANSFER", "Shipped from " + x.getFromBaseName() + " to " + x.getToBaseName() + " (" + x.getReference() + ")", actor(actor));
        return transfer(transferId);
    }

    @Transactional
    public Transfer receive(int transferId, String actor) {
        Transfer x = transfer(transferId);
        require(x, TransferStatus.RECEIVED);
        transfers.markReceived(transferId);
        tools.moveToBase(x.getToolId(), x.getToBaseId());
        events.insert(x.getToolId(), "TRANSFER", "Received at " + x.getToBaseName() + " (" + x.getReference() + ")", actor(actor));
        return transfer(transferId);
    }

    @Transactional
    public Transfer cancel(int transferId, String actor) {
        Transfer x = transfer(transferId);
        require(x, TransferStatus.CANCELLED);
        transfers.markCancelled(transferId);
        events.insert(x.getToolId(), "TRANSFER", "Transfer " + x.getReference() + " cancelled", actor(actor));
        return transfer(transferId);
    }

    private void require(Transfer x, TransferStatus next) {
        if (!x.getStatus().canMoveTo(next)) {
            throw new RuleException(x.getReference() + " is " + x.getStatus().getLabel().toLowerCase()
                + ", so it can't be marked " + next.getLabel().toLowerCase());
        }
    }

    private void markLate(Transfer x) {
        x.setLate(x.getStatus() == TransferStatus.SHIPPED && x.getEta().isBefore(today()));
    }

    static String actor(String actor) {
        String a = Inputs.text(actor);
        return a.isEmpty() ? "Unknown" : (a.length() > 60 ? a.substring(0, 60) : a);
    }

    static <E extends Enum<E>> E parse(Class<E> type, String text, String field) {
        try {
            return Enum.valueOf(type, text.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ValidationException(Map.of(field, "Unknown " + field + ": " + text));
        }
    }

    static int parseId(String text, String field) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new ValidationException(Map.of(field, "Unknown " + field + ": " + text));
        }
    }
}
