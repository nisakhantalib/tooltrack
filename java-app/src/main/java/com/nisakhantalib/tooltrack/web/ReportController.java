package com.nisakhantalib.tooltrack.web;

import com.nisakhantalib.tooltrack.service.ReportService;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class ReportController {
    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/reports")
    public String page(Model model) {
        model.addAttribute("nav", "reports");
        return "reports";
    }

    @GetMapping("/reports/readiness.pdf")
    public ResponseEntity<byte[]> readiness() {
        return TransferController.pdf(reports.readinessReport(), reports.readinessFileName());
    }
}
