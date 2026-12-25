package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.model.Role;
import com.nisakhantalib.tooltrack.security.Allowed;
import com.nisakhantalib.tooltrack.security.CurrentUser;
import com.nisakhantalib.tooltrack.security.SessionToken;
import com.nisakhantalib.tooltrack.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Arrays;
import java.util.Optional;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

/**
 * Runs before every page. Checks the signed sign-in cookie, loads the account (so a deactivated account loses
 * access at once), and checks the role against the controller method:
 * <ul>
 *   <li>@Allowed on the method: only those roles.</li>
 *   <li>No annotation: any role may read (GET); only technicians and supervisors may change data (POST).</li>
 * </ul>
 * Not signed in: a page request goes to the login page and comes back afterwards; a form post gets 401.
 */
public class AuthInterceptor implements HandlerInterceptor {
    private final AuthService auth;
    private final SessionToken tokens;
    private final Clock clock;

    public AuthInterceptor(AuthService auth, SessionToken tokens, Clock clock) {
        this.auth = auth;
        this.tokens = tokens;
        this.clock = clock;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        Optional<CurrentUser> me = tokens.verify(Csrf.Cookies.read(req, SessionToken.COOKIE), clock.instant())
            .flatMap(c -> auth.activeUser(c.username()))
            .map(u -> new CurrentUser(u.username(), u.fullName(), u.role()));
        if (me.isEmpty()) {
            if ("GET".equalsIgnoreCase(req.getMethod())) {
                String path = req.getRequestURI().substring(req.getContextPath().length());
                String back = path + (req.getQueryString() == null ? "" : "?" + req.getQueryString());
                res.sendRedirect(req.getContextPath() + "/login" + ("/".equals(back) ? "" : "?next=" + URLEncoder.encode(back, StandardCharsets.UTF_8)));
            } else {
                res.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Your sign-in has expired. Sign in again and repeat the change.");
            }
            return false;
        }
        CurrentUser user = me.get();
        req.setAttribute(CurrentUser.ATTRIBUTE, user);
        if (!allowed(user.role(), req.getMethod(), handler)) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Your role (" + user.role().getLabel() + ") can't do this. "
                + user.role().getDescription());
            return false;
        }
        return true;
    }

    static boolean allowed(Role role, String method, Object handler) {
        if (handler instanceof HandlerMethod hm) {
            Allowed rule = hm.getMethodAnnotation(Allowed.class);
            if (rule != null) return Arrays.asList(rule.value()).contains(role);
        }
        return "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method) || role.canChange();
    }

    @Override
    public void postHandle(HttpServletRequest req, HttpServletResponse res, Object handler, ModelAndView mav) {
        if (mav != null && mav.getViewName() != null && !mav.getViewName().startsWith("redirect:")) {
            mav.addObject(CurrentUser.ATTRIBUTE, req.getAttribute(CurrentUser.ATTRIBUTE));
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse res, Object handler, Exception ex) { }
}
