package com.nisakhantalib.tooltrack.web;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.support.AbstractFlashMapManager;

/**
 * Keeps flash messages ("WO-00025 opened for MWD-2215.") in a short-lived cookie instead of the server session,
 * so the message survives the redirect even if the next request is answered by a different copy of the app.
 * Only text values are stored, and the pages print them with &lt;c:out&gt;, so a tampered cookie can't inject HTML.
 */
public class CookieFlashMapManager extends AbstractFlashMapManager {
    static final String COOKIE = "TT_FLASH";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final int MAX_LENGTH = 3000;

    @Override
    @SuppressWarnings("unchecked")
    protected List<FlashMap> retrieveFlashMaps(HttpServletRequest req) {
        String raw = Csrf.Cookies.read(req, COOKIE);
        if (raw == null || raw.isEmpty() || raw.length() > MAX_LENGTH) return null;
        try {
            String json = new String(Base64.getUrlDecoder().decode(raw), StandardCharsets.UTF_8);
            List<Map<String, Object>> entries = JSON.readValue(json, new TypeReference<List<Map<String, Object>>>() { });
            List<FlashMap> maps = new ArrayList<>();
            for (Map<String, Object> e : entries) {
                FlashMap m = new FlashMap();
                m.setTargetRequestPath((String) e.get("path"));
                Map<String, List<String>> params = (Map<String, List<String>>) e.get("params");
                if (params != null) params.forEach((k, vs) -> vs.forEach(v -> m.addTargetRequestParam(k, v)));
                Map<String, String> attrs = (Map<String, String>) e.get("attrs");
                if (attrs != null) m.putAll(attrs);
                m.setExpirationTime(((Number) e.get("expires")).longValue());
                maps.add(m);
            }
            return maps;
        } catch (Exception ex) {
            return null;   // unreadable cookie: ignore it
        }
    }

    @Override
    protected void updateFlashMaps(List<FlashMap> maps, HttpServletRequest req, HttpServletResponse res) {
        if (maps == null || maps.isEmpty()) {
            if (Csrf.Cookies.read(req, COOKIE) != null) Csrf.Cookies.write(req, res, COOKIE, "", 0);
            return;
        }
        List<Map<String, Object>> entries = new ArrayList<>();
        for (FlashMap m : maps) {
            Map<String, String> attrs = new LinkedHashMap<>();
            m.forEach((k, v) -> attrs.put(k, String.valueOf(v)));
            Map<String, Object> e = new LinkedHashMap<>();
            e.put("path", m.getTargetRequestPath());
            e.put("params", new LinkedHashMap<>(m.getTargetRequestParams()));
            e.put("attrs", attrs);
            e.put("expires", m.getExpirationTime());
            entries.add(e);
        }
        try {
            String value = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(JSON.writeValueAsString(entries).getBytes(StandardCharsets.UTF_8));
            if (value.length() <= MAX_LENGTH) Csrf.Cookies.write(req, res, COOKIE, value, 180);
        } catch (Exception ex) {
            // a message that can't be stored is simply not shown
        }
    }
}
