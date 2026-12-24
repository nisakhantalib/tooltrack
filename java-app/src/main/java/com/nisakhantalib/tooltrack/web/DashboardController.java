package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.service.DashboardService;
import com.nisakhantalib.tooltrack.service.ToolService;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class DashboardController {
    private final DashboardService dashboard;
    private final ToolService tools;

    public DashboardController(DashboardService dashboard, ToolService tools) {
        this.dashboard = dashboard;
        this.tools = tools;
    }

    @GetMapping("/")
    @SuppressWarnings("unchecked")
    public String dashboard(Model model) {
        Map<String, Object> s = dashboard.summary();
        model.addAttribute("nav", "dashboard");
        model.addAttribute("s", s);
        model.addAttribute("baseChart", Charts.toolsByBase((List<Map<String, Object>>) s.get("perBase")));
        model.addAttribute("monthChart", Charts.columns((Map<String, Integer>) s.get("completedByMonth")));
        model.addAttribute("readinessRing", Charts.ring((Long) s.get("readinessPercent"), "#17703f"));
        model.addAttribute("events", tools.recentEvents(8));
        model.addAttribute("todayText", tools.today().format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.ENGLISH)));
        return "dashboard";
    }
}
