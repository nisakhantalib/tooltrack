package com.nisakhantalib.tooltrack.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

/**
 * CSRF protection for the HTML forms. Before a request: refuses any POST without the session's token.
 * After a request: adds the token to every page so its forms can send it back.
 */
public class CsrfInterceptor implements HandlerInterceptor {
    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        if ("POST".equalsIgnoreCase(req.getMethod()) && !Csrf.isValid(req)) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Form expired. Go back, reload the page and try again.");
            return false;
        }
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest req, HttpServletResponse res, Object handler, ModelAndView mav) {
        // Not on redirects, so the token never ends up in a URL.
        if (mav != null && mav.getViewName() != null && !mav.getViewName().startsWith("redirect:")) {
            mav.addObject("csrf", Csrf.token(req, res));
        }
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse res, Object handler, Exception ex) { }
}
