package com.nisakhantalib.tooltrack.web;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Cross-site request forgery protection for the HTML forms, without server sessions ("double-submit cookie").
 * The browser gets a random token in a cookie, every form sends the same token in a hidden field,
 * and a POST is accepted only when the two match. Another site can make the browser send the cookie,
 * but it can't read it, so it can't put the right value in the form.
 * No session is needed, so it keeps working when the app runs as several copies behind a load balancer.
 */
public final class Csrf {
    static final String COOKIE = "TT_CSRF";
    private static final SecureRandom RANDOM = new SecureRandom();

    private Csrf() { }

    /** The token for this browser; creates it (and sets the cookie) on the first page view. */
    public static String token(HttpServletRequest req, HttpServletResponse res) {
        String existing = Cookies.read(req, COOKIE);
        if (existing != null && existing.length() >= 32) return existing;
        Object made = req.getAttribute(COOKIE);   // already made earlier in this request
        if (made != null) return (String) made;
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        req.setAttribute(COOKIE, token);
        Cookies.write(req, res, COOKIE, token, -1);
        return token;
    }

    public static boolean isValid(HttpServletRequest req) {
        String expected = Cookies.read(req, COOKIE);
        String sent = req.getParameter("_csrf");
        return expected != null && sent != null
            && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), sent.getBytes(StandardCharsets.UTF_8));
    }

    /** Small helpers for HttpOnly, SameSite=Lax cookies scoped to the app's path. */
    static final class Cookies {
        private Cookies() { }

        static String read(HttpServletRequest req, String name) {
            if (req.getCookies() == null) return null;
            for (Cookie c : req.getCookies()) {
                if (name.equals(c.getName())) return c.getValue();
            }
            return null;
        }

        /** maxAge: -1 for a browser-session cookie, 0 to delete. */
        static void write(HttpServletRequest req, HttpServletResponse res, String name, String value, int maxAge) {
            write(req, res, name, value, maxAge, req.getContextPath().isEmpty() ? "/" : req.getContextPath());
        }

        static void write(HttpServletRequest req, HttpServletResponse res, String name, String value, int maxAge, String path) {
            Cookie c = new Cookie(name, value);
            c.setPath(path);
            c.setHttpOnly(true);
            c.setMaxAge(maxAge);
            c.setSecure(req.isSecure() || "https".equalsIgnoreCase(req.getHeader("X-Forwarded-Proto")));
            c.setAttribute("SameSite", "Lax");
            res.addCookie(c);
        }
    }
}
