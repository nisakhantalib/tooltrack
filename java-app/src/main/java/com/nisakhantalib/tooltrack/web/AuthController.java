package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.model.AppUser;
import com.nisakhantalib.tooltrack.model.Role;
import com.nisakhantalib.tooltrack.security.SessionToken;
import com.nisakhantalib.tooltrack.service.AuthService;
import com.nisakhantalib.tooltrack.service.AuthService.SignInException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.Duration;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Sign in and sign out. The sign-in cookie lasts 8 hours (one shift) and is signed, so it can't be edited. */
@Controller
public class AuthController {
    static final Duration SESSION = Duration.ofHours(8);

    private final AuthService auth;
    private final SessionToken tokens;
    private final Clock clock;

    public AuthController(AuthService auth, SessionToken tokens, Clock clock) {
        this.auth = auth;
        this.tokens = tokens;
        this.clock = clock;
    }

    @GetMapping("/login")
    public String form(@RequestParam(required = false) String next, Model model) {
        model.addAttribute("next", safeNext(next));
        model.addAttribute("roles", Role.values());
        return "login";
    }

    @PostMapping("/login")
    public String signIn(@RequestParam(required = false) String username, @RequestParam(required = false) String password,
                         @RequestParam(required = false) String next, HttpServletRequest req, HttpServletResponse res, Model model) {
        try {
            AppUser u = auth.signIn(username, password, clientIp(req));
            String token = tokens.issue(u.username(), u.role().name(), u.fullName(), clock.instant().plus(SESSION));
            // Path "/" so the PHP module under /analytics can read the same sign-in.
            Csrf.Cookies.write(req, res, SessionToken.COOKIE, token, (int) SESSION.getSeconds(), "/");
            return "redirect:" + safeNext(next);
        } catch (SignInException e) {
            res.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            model.addAttribute("error", e.getMessage());
            model.addAttribute("username", username == null ? "" : username.trim());
            model.addAttribute("next", safeNext(next));
            model.addAttribute("roles", Role.values());
            return "login";
        }
    }

    @PostMapping("/logout")
    public String signOut(HttpServletRequest req, HttpServletResponse res) {
        Csrf.Cookies.write(req, res, SessionToken.COOKIE, "", 0, "/");
        return "redirect:/login?signedOut";
    }

    /** Only a path inside this app, so the login page can't be used to send people to another site. */
    static String safeNext(String next) {
        if (next == null || !next.startsWith("/") || next.startsWith("//") || next.contains("\\") || next.contains("://")) return "/";
        return next;
    }

    /** Behind Vercel or another proxy the browser's address is the first entry of X-Forwarded-For. */
    static String clientIp(HttpServletRequest req) {
        String fwd = req.getHeader("X-Forwarded-For");
        String ip = fwd != null && !fwd.isBlank() ? fwd.split(",")[0].trim() : req.getRemoteAddr();
        return ip != null && ip.length() > 45 ? ip.substring(0, 45) : ip;
    }
}
