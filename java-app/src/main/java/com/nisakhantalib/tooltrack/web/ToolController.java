package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.model.Tool;
import com.nisakhantalib.tooltrack.model.ToolStatus;
import com.nisakhantalib.tooltrack.model.WorkOrder;
import com.nisakhantalib.tooltrack.security.CurrentUser;
import com.nisakhantalib.tooltrack.service.RuleException;
import com.nisakhantalib.tooltrack.service.ToolService;
import com.nisakhantalib.tooltrack.service.ValidationException;
import com.nisakhantalib.tooltrack.service.WorkOrderService;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Tool list, tool detail with its history, and the dispatch and return actions. */
@Controller
public class ToolController {
    static final List<String> RIGS = List.of("Rig Kenari-A", "Platform Merbau-B", "Rig Seroja-1", "Platform Tembusu-C");

    private final ToolService tools;
    private final WorkOrderService workOrders;

    public ToolController(ToolService tools, WorkOrderService workOrders) {
        this.tools = tools;
        this.workOrders = workOrders;
    }

    @GetMapping("/tools")
    public String list(@RequestParam(required = false) String status, @RequestParam(required = false) String base,
                       @RequestParam(required = false) String category, @RequestParam(required = false) String q, Model model) {
        List<Tool> list = tools.list(status, base, category, q);
        model.addAttribute("nav", "tools");
        model.addAttribute("tools", list);
        model.addAttribute("statuses", ToolStatus.values());
        model.addAttribute("bases", tools.bases());
        model.addAttribute("categories", tools.categories());
        model.addAttribute("f", new Filter(status, base, category, q));
        return "tools";
    }

    @GetMapping("/tools/view")
    public String view(@RequestParam("id") int id, Model model) {
        Tool t = tools.get(id);
        model.addAttribute("nav", "tools");
        model.addAttribute("t", t);
        model.addAttribute("history", tools.history(id));
        model.addAttribute("workOrders", workOrders.forTool(id));
        model.addAttribute("transfers", tools.transfers(null, id));
        model.addAttribute("bases", tools.bases());
        model.addAttribute("rigs", RIGS);
        model.addAttribute("minDate", tools.today());
        return "tool";
    }

    @PostMapping("/tools/dispatch")
    public String dispatch(@RequestParam("id") int id, @RequestParam(required = false) String rig,
                           @RequestAttribute(CurrentUser.ATTRIBUTE) CurrentUser me, RedirectAttributes ra) {
        try {
            Tool t = tools.dispatch(id, rig, me.fullName());
            Flash.ok(ra, t.getSerialNo() + " sent to " + t.getLocation() + ".");
        } catch (RuleException | ValidationException e) {
            Flash.error(ra, e);
        }
        return "redirect:/tools/view?id=" + id;
    }

    @PostMapping("/tools/return")
    public String returnFromJob(@RequestParam("id") int id, @RequestAttribute(CurrentUser.ATTRIBUTE) CurrentUser me,
                                RedirectAttributes ra) {
        try {
            WorkOrder w = tools.returnFromJob(id, me.fullName());
            Flash.ok(ra, "Back at base and in maintenance. " + w.getReference() + " (post-job inspection) opened, due " + w.getDueText() + ".");
        } catch (RuleException e) {
            Flash.error(ra, e);
        }
        return "redirect:/tools/view?id=" + id;
    }

    /** The current filter values, so the form keeps them after submitting. */
    public record Filter(String status, String base, String category, String q) {
        public String getStatus() { return status == null ? "" : status; }
        public String getBase() { return base == null ? "" : base; }
        public String getCategory() { return category == null ? "" : category; }
        public String getQ() { return q == null ? "" : q; }
    }
}
