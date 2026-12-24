package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.model.Priority;
import com.nisakhantalib.tooltrack.model.ToolStatus;
import com.nisakhantalib.tooltrack.model.WorkOrder;
import com.nisakhantalib.tooltrack.model.WorkOrderStatus;
import com.nisakhantalib.tooltrack.model.WorkOrderType;
import com.nisakhantalib.tooltrack.service.NewWorkOrder;
import com.nisakhantalib.tooltrack.service.People;
import com.nisakhantalib.tooltrack.service.RuleException;
import com.nisakhantalib.tooltrack.service.ToolService;
import com.nisakhantalib.tooltrack.service.ValidationException;
import com.nisakhantalib.tooltrack.service.WorkOrderService;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class WorkOrderController {
    private final WorkOrderService workOrders;
    private final ToolService tools;

    public WorkOrderController(WorkOrderService workOrders, ToolService tools) {
        this.workOrders = workOrders;
        this.tools = tools;
    }

    @GetMapping("/work-orders")
    public String list(@RequestParam(required = false) String status, @RequestParam(required = false) String type,
                       @RequestParam(required = false) String q, @RequestParam(defaultValue = "1") int page, Model model) {
        String s = status == null ? "OPEN_ALL" : status;
        model.addAttribute("nav", "work-orders");
        model.addAttribute("p", workOrders.list(s, type, q, page));
        model.addAttribute("statuses", WorkOrderStatus.values());
        model.addAttribute("types", WorkOrderType.values());
        model.addAttribute("selectedStatus", s);
        model.addAttribute("selectedType", type == null ? "" : type);
        model.addAttribute("q", q == null ? "" : q);
        return "work-orders";
    }

    @GetMapping("/work-orders/new")
    public String newForm(@RequestParam(required = false) String toolId, @RequestParam(required = false) String type, Model model) {
        // ?type=CERTIFICATION comes from the "certificate expired" box on a tool's page
        String t = "CERTIFICATION".equals(type) ? type : "REPAIR";
        String title = "CERTIFICATION".equals(type) ? "Recertify: load test and inspection" : null;
        return form(model, new NewWorkOrder(toolId, t, title, null, "CERTIFICATION".equals(type) ? "HIGH" : "MEDIUM", null, null), Map.of());
    }

    @PostMapping("/work-orders/new")
    public String create(@RequestParam(required = false) String toolId, @RequestParam(required = false) String type,
                         @RequestParam(required = false) String title, @RequestParam(required = false) String description,
                         @RequestParam(required = false) String priority, @RequestParam(required = false) String assignee,
                         @RequestParam(required = false) String dueDate, @RequestParam(required = false) String actor,
                         Model model, HttpServletResponse res, RedirectAttributes ra) {
        NewWorkOrder input = new NewWorkOrder(toolId, type, title, description, priority, assignee, dueDate);
        try {
            WorkOrder w = workOrders.create(input, actor == null || actor.isBlank() ? assignee : actor);
            Flash.ok(ra, w.getReference() + " opened for " + w.getToolSerial() + ".");
            return "redirect:/work-orders/view?id=" + w.getId();
        } catch (ValidationException e) {
            res.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return form(model, input, e.getFieldErrors());
        } catch (RuleException e) {
            res.setStatus(HttpServletResponse.SC_CONFLICT);
            model.addAttribute("ruleError", e.getMessage());
            return form(model, input, Map.of());
        }
    }

    @GetMapping("/work-orders/view")
    public String view(@RequestParam("id") int id, Model model) {
        model.addAttribute("nav", "work-orders");
        model.addAttribute("w", workOrders.get(id));
        model.addAttribute("people", People.EVERYONE);
        return "work-order";
    }

    @PostMapping("/work-orders/status")
    public String changeStatus(@RequestParam("id") int id, @RequestParam("status") String status,
                               @RequestParam(required = false) String actor, RedirectAttributes ra) {
        try {
            WorkOrder w = workOrders.changeStatus(id, status, actor);
            Flash.ok(ra, w.getReference() + " is now " + w.getStatus().getLabel().toLowerCase() + ".");
        } catch (RuleException | ValidationException e) {
            Flash.error(ra, e);
        }
        return "redirect:/work-orders/view?id=" + id;
    }

    private String form(Model model, NewWorkOrder input, Map<String, String> errors) {
        model.addAttribute("nav", "work-orders");
        model.addAttribute("input", input);
        model.addAttribute("errors", errors);
        model.addAttribute("tools", tools.list(null, null, null, null).stream()
            .filter(t -> t.getStatus() == ToolStatus.AVAILABLE || t.getStatus() == ToolStatus.IN_MAINTENANCE).toList());
        model.addAttribute("types", WorkOrderType.values());
        model.addAttribute("priorities", Priority.values());
        model.addAttribute("technicians", People.TECHNICIANS);
        model.addAttribute("minDate", tools.today());
        return "work-order-form";
    }
}
