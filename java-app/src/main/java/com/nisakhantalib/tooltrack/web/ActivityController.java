package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.model.Role;
import com.nisakhantalib.tooltrack.model.ToolEvent;
import com.nisakhantalib.tooltrack.security.Allowed;
import com.nisakhantalib.tooltrack.security.CurrentUser;
import com.nisakhantalib.tooltrack.service.AuthService;
import com.nisakhantalib.tooltrack.service.ToolService;
import com.nisakhantalib.tooltrack.service.ValidationException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The audit trail across all tools (who did what, when) with a CSV export, and the Team page where supervisors
 * see the accounts, the sign-in log and can unlock a locked account.
 */
@Controller
public class ActivityController {
    private final ToolService tools;
    private final AuthService auth;

    public ActivityController(ToolService tools, AuthService auth) {
        this.tools = tools;
        this.auth = auth;
    }

    @GetMapping("/activity")
    public String activity(@RequestParam(required = false) String actor, @RequestParam(required = false) String type,
                           @RequestParam(required = false) String from, @RequestParam(required = false) String to, Model model) {
        model.addAttribute("nav", "activity");
        model.addAttribute("actors", tools.activityActors());
        model.addAttribute("types", tools.activityTypes());
        model.addAttribute("f", new Filter(actor, type, from, to));
        try {
            model.addAttribute("events", tools.activity(actor, type, from, to));
        } catch (ValidationException e) {
            model.addAttribute("events", List.of());
            model.addAttribute("filterError", String.join(" ", e.getFieldErrors().values()));
        }
        model.addAttribute("limit", ToolService.ACTIVITY_LIMIT);
        return "activity";
    }

    @GetMapping("/activity.csv")
    public ResponseEntity<byte[]> csv(@RequestParam(required = false) String actor, @RequestParam(required = false) String type,
                                      @RequestParam(required = false) String from, @RequestParam(required = false) String to) {
        StringBuilder out = new StringBuilder("time,tool,type,description,done_by\r\n");
        for (ToolEvent e : tools.activity(actor, type, from, to)) {
            out.append(cell(e.getEventTime().withNano(0).toString().replace('T', ' '))).append(',').append(cell(e.getToolSerial())).append(',')
               .append(cell(e.getEventType())).append(',').append(cell(e.getDescription())).append(',')
               .append(cell(e.getActor())).append("\r\n");
        }
        // UTF-8 byte order mark so Excel opens names with accents correctly.
        byte[] body = ("\uFEFF" + out).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
            .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("tooltrack-activity.csv").build().toString())
            .body(body);
    }

    /**
     * One CSV cell. Quotes are doubled and the cell is quoted. A value starting with = + - or @ gets a leading
     * apostrophe, so Excel shows it as text instead of running it as a formula (CSV injection).
     */
    static String cell(String value) {
        String v = value == null ? "" : value;
        if (!v.isEmpty() && "=+-@".indexOf(v.charAt(0)) >= 0) v = "'" + v;
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    @GetMapping("/team")
    @Allowed(Role.SUPERVISOR)
    public String team(Model model) {
        model.addAttribute("nav", "team");
        model.addAttribute("users", auth.allUsers());
        model.addAttribute("signIns", auth.recentSignIns(40));
        model.addAttribute("roles", Role.values());
        return "team";
    }

    @PostMapping("/team/unlock")
    @Allowed(Role.SUPERVISOR)
    public String unlock(@RequestParam("username") String username, @RequestAttribute(CurrentUser.ATTRIBUTE) CurrentUser me,
                         RedirectAttributes ra) {
        auth.unlock(username);
        Flash.ok(ra, username + " is unlocked and can sign in again.");
        return "redirect:/team";
    }

    public record Filter(String actor, String type, String from, String to) {
        public String getActor() { return actor == null ? "" : actor; }
        public String getType() { return type == null ? "" : type; }
        public String getFrom() { return from == null ? "" : from; }
        public String getTo() { return to == null ? "" : to; }
    }
}
