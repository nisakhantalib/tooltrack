package com.nisakhantalib.tooltrack.service;

import com.nisakhantalib.tooltrack.dao.EventDao;
import com.nisakhantalib.tooltrack.dao.ToolDao;
import com.nisakhantalib.tooltrack.dao.WorkOrderDao;
import com.nisakhantalib.tooltrack.model.Priority;
import com.nisakhantalib.tooltrack.model.Tool;
import com.nisakhantalib.tooltrack.model.ToolStatus;
import com.nisakhantalib.tooltrack.model.WorkOrder;
import com.nisakhantalib.tooltrack.model.WorkOrderStatus;
import com.nisakhantalib.tooltrack.model.WorkOrderType;
import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Maintenance work orders. Opening one takes an available tool out of service; closing the last one
 * returns it to service, and a finished certification renews the tool's certificate for 12 months.
 */
@Service
public class WorkOrderService {
    public static final int PAGE_SIZE = 12;
    public static final int TITLE_MAX = 120;
    public static final int CERTIFICATE_MONTHS = 12;

    private final WorkOrderDao workOrders;
    private final ToolDao tools;
    private final EventDao events;
    private final Clock clock;

    public WorkOrderService(WorkOrderDao workOrders, ToolDao tools, EventDao events, Clock clock) {
        this.workOrders = workOrders; this.tools = tools; this.events = events; this.clock = clock;
    }

    public LocalDate today() { return LocalDate.now(clock); }

    /** status can be a status name, "OPEN_ALL" for open and in progress, or blank for all. */
    public Page<WorkOrder> list(String status, String type, String search, int page) {
        boolean openAll = "OPEN_ALL".equalsIgnoreCase(status == null ? "" : status.trim());
        WorkOrderStatus s = (status == null || status.isBlank() || openAll) ? null : ToolService.parse(WorkOrderStatus.class, status, "status");
        WorkOrderType t = (type == null || type.isBlank()) ? null : ToolService.parse(WorkOrderType.class, type, "type");
        int total = workOrders.count(s, openAll, t, null, search);
        int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int p = Math.min(Math.max(page, 1), pages);
        List<WorkOrder> items = workOrders.find(s, openAll, t, null, search, PAGE_SIZE, (p - 1) * PAGE_SIZE);
        mark(items);
        return new Page<>(items, p, PAGE_SIZE, total);
    }

    public List<WorkOrder> forTool(int toolId) {
        List<WorkOrder> items = workOrders.find(null, false, null, toolId, null, 0, 0);
        mark(items);
        return items;
    }

    public List<WorkOrder> all() {
        List<WorkOrder> items = workOrders.find(null, false, null, null, null, 0, 0);
        mark(items);
        return items;
    }

    public WorkOrder get(int id) {
        WorkOrder w = workOrders.findById(id).orElseThrow(() -> new NotFoundException("Work order " + id + " not found"));
        w.setOverdue(w.isOverdueOn(today()));
        return w;
    }

    @Transactional
    public WorkOrder create(NewWorkOrder in, String actor) {
        Map<String, String> errors = new LinkedHashMap<>();
        Integer toolId = Inputs.integer(in.toolId(), "toolId", "Choose a tool", errors);
        Tool tool = null;
        if (toolId != null) {
            tool = tools.findById(toolId).orElse(null);
            if (tool == null) errors.put("toolId", "Tool not found");
        }
        WorkOrderType type = Inputs.choice(WorkOrderType.class, in.type(), "type", "Choose the work order type", errors);
        String title = Inputs.text(in.title());
        if (title.isEmpty()) errors.put("title", "Enter a title");
        else if (title.length() > TITLE_MAX) errors.put("title", "Title must be " + TITLE_MAX + " characters or fewer");
        String description = Inputs.text(in.description());
        if (description.length() > 1000) errors.put("description", "Description must be 1000 characters or fewer");
        Priority priority = Inputs.choice(Priority.class, in.priority(), "priority", "Choose Low, Medium or High", errors);
        String assignee = Inputs.text(in.assignee());
        if (assignee.isEmpty()) errors.put("assignee", "Choose a technician");
        LocalDate due = Inputs.date(in.dueDate(), "dueDate", today(), "Due date can't be in the past", errors);
        if (!errors.isEmpty()) throw new ValidationException(errors);

        if (tool.getStatus() == ToolStatus.ON_JOB || tool.getStatus() == ToolStatus.IN_TRANSIT) {
            throw new RuleException(tool.getSerialNo() + " is " + tool.getStatus().getLabel().toLowerCase()
                + "; work orders can only be opened for tools at a base");
        }
        WorkOrder w = new WorkOrder();
        w.setToolId(toolId);
        w.setType(type);
        w.setTitle(title);
        w.setDescription(description.isEmpty() ? null : description);
        w.setPriority(priority);
        w.setAssignee(assignee);
        w.setDueDate(due);
        int id = workOrders.insert(w);
        if (tool.getStatus() == ToolStatus.AVAILABLE) tools.updateStatus(toolId, ToolStatus.IN_MAINTENANCE, null);
        events.insert(toolId, "WORK_ORDER", type.getLabel() + " opened: " + title + " (assigned to " + assignee + ")", ToolService.actor(actor));
        return get(id);
    }

    /** Moves a work order along its workflow, and applies the effects on the tool. */
    @Transactional
    public WorkOrder changeStatus(int id, String newStatus, Actor actor) {
        WorkOrderStatus next = ToolService.parse(WorkOrderStatus.class, newStatus == null ? "" : newStatus, "status");
        WorkOrder w = get(id);
        if (!w.getStatus().canMoveTo(next)) {
            throw new RuleException("Can't move " + w.getReference() + " from " + w.getStatus().getLabel() + " to " + next.getLabel());
        }
        String problem = needsSupervisor(w, next);
        if (problem != null && !actor.isSupervisor()) throw new RuleException(problem);
        workOrders.updateStatus(id, next);
        String who = ToolService.actor(actor.name());
        if (next == WorkOrderStatus.IN_PROGRESS) {
            events.insert(w.getToolId(), "WORK_ORDER", w.getReference() + " started: " + w.getTitle(), who);
        } else if (next.isClosed()) {
            if (next == WorkOrderStatus.DONE && w.getType() == WorkOrderType.CERTIFICATION) {
                LocalDate due = today().plusMonths(CERTIFICATE_MONTHS);
                tools.updateCertificate(w.getToolId(), due, today());
                events.insert(w.getToolId(), "CERTIFICATE", "Certificate renewed until " + due, who);
            }
            events.insert(w.getToolId(), "MAINTENANCE", w.getReference() + " " + next.getLabel().toLowerCase() + ": " + w.getTitle(), who);
            Tool tool = tools.findById(w.getToolId()).orElseThrow();
            if (tool.getStatus() == ToolStatus.IN_MAINTENANCE && workOrders.countOpenForTool(w.getToolId()) == 0) {
                tools.updateStatus(w.getToolId(), ToolStatus.AVAILABLE, null);
                events.insert(w.getToolId(), "STATUS", "Back in service at " + tool.getBaseName(), "System");
            }
        }
        return get(id);
    }

    /**
     * Steps only a supervisor may take, or null if anyone who can change data may. Cancelling drops planned work,
     * and finishing a certification renews the tool's certificate, so both need a supervisor's sign-off.
     */
    public static String needsSupervisor(WorkOrder w, WorkOrderStatus next) {
        if (next == WorkOrderStatus.CANCELLED) return "Only a base supervisor can cancel a work order";
        if (next == WorkOrderStatus.DONE && w.getType() == WorkOrderType.CERTIFICATION) {
            return "A certification renews the certificate, so a base supervisor has to sign it off";
        }
        return null;
    }

    private void mark(List<WorkOrder> items) {
        LocalDate today = today();
        items.forEach(w -> w.setOverdue(w.isOverdueOn(today)));
    }
}
