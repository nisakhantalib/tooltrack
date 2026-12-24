package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.service.ValidationException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** One-time messages shown at the top of the next page after an action, for example "MWD-2215 sent to Rig Kenari-A". */
final class Flash {
    private Flash() { }

    static void ok(RedirectAttributes ra, String message) { ra.addFlashAttribute("flashOk", message); }

    static void error(RedirectAttributes ra, RuntimeException e) {
        String message = e instanceof ValidationException v ? String.join(" ", v.getFieldErrors().values()) : e.getMessage();
        ra.addFlashAttribute("flashError", message);
    }
}
