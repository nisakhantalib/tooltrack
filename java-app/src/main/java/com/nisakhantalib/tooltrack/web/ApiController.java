package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.model.Base;
import com.nisakhantalib.tooltrack.model.Tool;
import com.nisakhantalib.tooltrack.model.ToolEvent;
import com.nisakhantalib.tooltrack.model.Transfer;
import com.nisakhantalib.tooltrack.model.WorkOrder;
import com.nisakhantalib.tooltrack.service.Actor;
import com.nisakhantalib.tooltrack.service.DashboardService;
import com.nisakhantalib.tooltrack.service.NewWorkOrder;
import com.nisakhantalib.tooltrack.service.Page;
import com.nisakhantalib.tooltrack.service.ToolService;
import com.nisakhantalib.tooltrack.service.WorkOrderService;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/**
 * REST API for other systems, the PHP module and the Python scripts. Reads are open; POST and PATCH need the
 * X-API-Key header (ApiKeyInterceptor). A caller with the key is a trusted system: it acts with supervisor rights,
 * and the "actor" it sends is written to the history. Errors become JSON in ApiExceptionHandler.
 */
@RestController
@RequestMapping("/api")
public class ApiController {
    private final ToolService tools;
    private final WorkOrderService workOrders;
    private final DashboardService dashboard;

    public ApiController(ToolService tools, WorkOrderService workOrders, DashboardService dashboard) {
        this.tools = tools;
        this.workOrders = workOrders;
        this.dashboard = dashboard;
    }

    @GetMapping("/bases")
    public List<Base> bases() { return tools.bases(); }

    @GetMapping("/tools")
    public List<Tool> tools(@RequestParam(required = false) String status, @RequestParam(required = false) String base,
                            @RequestParam(required = false) String category, @RequestParam(required = false) String q) {
        return tools.list(status, base, category, q);
    }

    @GetMapping("/tools/{id}")
    public Tool tool(@PathVariable("id") int id) { return tools.get(id); }

    @GetMapping("/tools/{id}/history")
    public List<ToolEvent> history(@PathVariable("id") int id) {
        tools.get(id);
        return tools.history(id);
    }

    @PostMapping("/tools")
    public ResponseEntity<Tool> createTool(@RequestBody Map<String, Object> body) {
        Tool t = tools.create(text(body, "serialNo"), text(body, "toolType"), text(body, "category"), text(body, "baseCode"),
            text(body, "certDue"), text(body, "lastService"), text(body, "actor"));
        return ResponseEntity.created(location(t.getId())).body(t);
    }

    @PostMapping("/tools/{id}/dispatch")
    public Tool dispatch(@PathVariable("id") int id, @RequestBody Map<String, Object> body) {
        return tools.dispatch(id, text(body, "rig"), text(body, "actor"));
    }

    @PostMapping("/tools/{id}/return")
    public WorkOrder returnFromJob(@PathVariable("id") int id, @RequestBody(required = false) Map<String, Object> body) {
        return tools.returnFromJob(id, body == null ? null : text(body, "actor"));
    }

    @GetMapping("/transfers")
    public List<Transfer> transfers(@RequestParam(required = false) String status) { return tools.transfers(status, null); }

    @GetMapping("/transfers/{id}")
    public Transfer transfer(@PathVariable("id") int id) { return tools.transfer(id); }

    @PostMapping("/transfers")
    public ResponseEntity<Transfer> requestTransfer(@RequestBody Map<String, Object> body) {
        Transfer x = tools.requestTransfer(text(body, "toolId"), text(body, "toBaseId"), text(body, "eta"),
            text(body, "requestedBy"), text(body, "note"));
        return ResponseEntity.created(location(x.getId())).body(x);
    }

    @PostMapping("/transfers/{id}/{action:approve|ship|receive|cancel}")
    public Transfer transferAction(@PathVariable("id") int id, @PathVariable("action") String action,
                                   @RequestBody(required = false) Map<String, Object> body) {
        String actor = body == null ? null : text(body, "actor");
        return switch (action) {
            case "approve" -> tools.approve(id, Actor.system(actor));
            case "ship" -> tools.ship(id, actor);
            case "receive" -> tools.receive(id, actor);
            default -> tools.cancel(id, Actor.system(actor));
        };
    }

    @GetMapping("/work-orders")
    public Page<WorkOrder> workOrders(@RequestParam(required = false) String status, @RequestParam(required = false) String type,
                                      @RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page) {
        return workOrders.list(status, type, q, page);
    }

    @GetMapping("/work-orders/{id}")
    public WorkOrder workOrder(@PathVariable("id") int id) { return workOrders.get(id); }

    @PostMapping("/work-orders")
    public ResponseEntity<WorkOrder> createWorkOrder(@RequestBody Map<String, Object> body) {
        WorkOrder w = workOrders.create(new NewWorkOrder(text(body, "toolId"), text(body, "type"), text(body, "title"),
            text(body, "description"), text(body, "priority"), text(body, "assignee"), text(body, "dueDate")), text(body, "actor"));
        return ResponseEntity.created(location(w.getId())).body(w);
    }

    @PatchMapping("/work-orders/{id}/status")
    public WorkOrder changeStatus(@PathVariable("id") int id, @RequestBody Map<String, Object> body) {
        return workOrders.changeStatus(id, text(body, "status"), Actor.system(text(body, "actor")));
    }

    @GetMapping("/summary")
    public Map<String, Object> summary() { return dashboard.summary(); }

    private static URI location(int id) {
        return ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}").buildAndExpand(id).toUri();
    }

    private static String text(Map<String, Object> body, String field) {
        Object v = body.get(field);
        return v == null ? null : String.valueOf(v);
    }
}
