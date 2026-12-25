package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.model.Transfer;
import com.nisakhantalib.tooltrack.model.TransferStatus;
import com.nisakhantalib.tooltrack.model.Role;
import com.nisakhantalib.tooltrack.security.Allowed;
import com.nisakhantalib.tooltrack.security.CurrentUser;
import com.nisakhantalib.tooltrack.service.Actor;
import com.nisakhantalib.tooltrack.service.ReportService;
import com.nisakhantalib.tooltrack.service.RuleException;
import com.nisakhantalib.tooltrack.service.ToolService;
import com.nisakhantalib.tooltrack.service.ValidationException;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Transfers between bases: request, approve (supervisor), ship, receive, cancel (supervisor), and the PDF transfer note. */
@Controller
public class TransferController {
    private final ToolService tools;
    private final ReportService reports;

    public TransferController(ToolService tools, ReportService reports) {
        this.tools = tools;
        this.reports = reports;
    }

    @GetMapping("/transfers")
    public String list(@RequestParam(required = false) String status, Model model) {
        model.addAttribute("nav", "transfers");
        model.addAttribute("transfers", tools.transfers(status, null));
        model.addAttribute("statuses", TransferStatus.values());
        model.addAttribute("selectedStatus", status == null ? "" : status);
        return "transfers";
    }

    @GetMapping("/transfers/view")
    public String view(@RequestParam("id") int id, Model model) {
        model.addAttribute("nav", "transfers");
        model.addAttribute("x", tools.transfer(id));
        return "transfer";
    }

    @PostMapping("/transfers/new")
    public String request(@RequestParam(required = false) String toolId, @RequestParam(required = false) String toBaseId,
                          @RequestParam(required = false) String eta, @RequestParam(required = false) String note,
                          @RequestAttribute(CurrentUser.ATTRIBUTE) CurrentUser me, RedirectAttributes ra) {
        try {
            Transfer x = tools.requestTransfer(toolId, toBaseId, eta, me.fullName(), note);
            Flash.ok(ra, x.getReference() + " requested: " + x.getToolSerial() + " to " + x.getToBaseName() + ".");
            return "redirect:/transfers/view?id=" + x.getId();
        } catch (RuleException | ValidationException e) {
            Flash.error(ra, e);
            return "redirect:/tools/view?id=" + toolId;
        }
    }

    @PostMapping("/transfers/{action:ship|receive}")
    public String move(@PathVariable("action") String action, @RequestParam("id") int id,
                       @RequestAttribute(CurrentUser.ATTRIBUTE) CurrentUser me, RedirectAttributes ra) {
        return done(ra, id, () -> "ship".equals(action) ? tools.ship(id, me.fullName()) : tools.receive(id, me.fullName()));
    }

    @PostMapping("/transfers/{action:approve|cancel}")
    @Allowed(Role.SUPERVISOR)
    public String decide(@PathVariable("action") String action, @RequestParam("id") int id,
                         @RequestAttribute(CurrentUser.ATTRIBUTE) CurrentUser me, RedirectAttributes ra) {
        Actor actor = new Actor(me.fullName(), me.role());
        return done(ra, id, () -> "approve".equals(action) ? tools.approve(id, actor) : tools.cancel(id, actor));
    }

    private String done(RedirectAttributes ra, int id, java.util.function.Supplier<Transfer> step) {
        try {
            Transfer x = step.get();
            Flash.ok(ra, x.getReference() + " is now " + x.getStatus().getLabel().toLowerCase() + ".");
        } catch (RuleException e) {
            Flash.error(ra, e);
        }
        return "redirect:/transfers/view?id=" + id;
    }

    @GetMapping("/transfers/note.pdf")
    public ResponseEntity<byte[]> note(@RequestParam("id") int id) {
        Transfer x = tools.transfer(id);
        return pdf(reports.transferNote(id), x.getReference() + ".pdf");
    }

    static ResponseEntity<byte[]> pdf(byte[] body, String fileName) {
        return ResponseEntity.ok()
            .contentType(MediaType.APPLICATION_PDF)
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(fileName).build().toString())
            .body(body);
    }
}
