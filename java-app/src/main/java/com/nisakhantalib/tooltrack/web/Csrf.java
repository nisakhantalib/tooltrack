package com.nisakhantalib.tooltrack.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Cross-site request forgery protection for the HTML forms. Each session gets a random token,
 * every form sends it back in a hidden field, and a POST without the matching token is refused.
 */
public final class Csrf {
    static final String ATTR = "csrfToken";
    private static final SecureRandom RANDOM = new SecureRandom();

    private Csrf() { }

    public static String token(HttpServletRequest req) {
        HttpSession session = req.getSession(true);
        String token = (String) session.getAttribute(ATTR);
        if (token == null) {
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            session.setAttribute(ATTR, token);
        }
        return token;
    }

    public static boolean isValid(HttpServletRequest req) {
        HttpSession session = req.getSession(false);
        String expected = session == null ? null : (String) session.getAttribute(ATTR);
        String sent = req.getParameter("_csrf");
        return expected != null && sent != null
            && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), sent.getBytes(StandardCharsets.UTF_8));
    }
}
