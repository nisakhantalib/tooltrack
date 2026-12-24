package com.nisakhantalib.tooltrack.service;

import com.nisakhantalib.tooltrack.model.Tool;
import com.nisakhantalib.tooltrack.model.Transfer;
import java.io.InputStream;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.sf.jasperreports.engine.JREmptyDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperCompileManager;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperFillManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import org.springframework.stereotype.Service;

/**
 * PDF documents built with JasperReports: the transfer note that travels with a tool, and the fleet
 * readiness report. Layouts are JRXML files in src/main/resources/reports, compiled once on first use.
 */
@Service
public class ReportService {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm");

    private final ToolService toolService;
    private final DashboardService dashboard;
    private final Map<String, JasperReport> compiled = new ConcurrentHashMap<>();

    public ReportService(ToolService toolService, DashboardService dashboard) {
        this.toolService = toolService;
        this.dashboard = dashboard;
    }

    public byte[] transferNote(int transferId) {
        Transfer x = toolService.transfer(transferId);
        Map<String, Object> p = new HashMap<>();
        p.put("REFERENCE", x.getReference());
        p.put("STATUS", x.getStatus().getLabel());
        p.put("GENERATED", toolService.today().format(DATE));
        p.put("FROM_BASE", x.getFromBaseName());
        p.put("TO_BASE", x.getToBaseName());
        p.put("TOOL_SERIAL", x.getToolSerial());
        p.put("TOOL_TYPE", x.getToolType());
        p.put("CERT_DUE", x.getToolCertDue().format(DATE));
        p.put("REQUESTED_BY", x.getRequestedBy());
        p.put("REQUESTED_AT", x.getRequestedAt().format(DATE_TIME));
        p.put("ETA", x.getEta().format(DATE));
        p.put("SHIPPED_AT", x.getShippedAt() == null ? "-" : x.getShippedAt().format(DATE_TIME));
        p.put("RECEIVED_AT", x.getReceivedAt() == null ? "-" : x.getReceivedAt().format(DATE_TIME));
        p.put("NOTE", x.getNote() == null ? "-" : x.getNote());
        return pdf("transfer_note", p, new JREmptyDataSource(1));
    }

    public byte[] readinessReport() {
        Map<String, Object> s = dashboard.summary();
        @SuppressWarnings("unchecked")
        Map<String, Integer> byStatus = (Map<String, Integer>) s.get("byStatus");
        Map<String, Object> p = new HashMap<>();
        p.put("GENERATED", toolService.today().format(DATE));
        p.put("TOTAL", String.valueOf(s.get("totalTools")));
        p.put("READY", s.get("ready") + " of " + s.get("atBase") + " at base (" + s.get("readinessPercent") + "%)");
        p.put("ON_JOB", String.valueOf(byStatus.get("ON_JOB")));
        p.put("IN_MAINTENANCE", String.valueOf(byStatus.get("IN_MAINTENANCE")));
        p.put("IN_TRANSIT", String.valueOf(byStatus.get("IN_TRANSIT")));
        p.put("EXPIRED", String.valueOf(s.get("expiredCount")));
        p.put("EXPIRING", String.valueOf(s.get("expiringCount")));

        List<Tool> tools = new ArrayList<>(toolService.list(null, null, null, null));
        tools.sort(Comparator.comparing(Tool::getBaseName).thenComparing(Tool::getSerialNo));
        List<Map<String, ?>> rows = new ArrayList<>();
        for (Tool t : tools) {
            Map<String, Object> r = new HashMap<>();
            r.put("baseName", t.getBaseName());
            r.put("serialNo", t.getSerialNo());
            r.put("toolType", t.getToolType());
            r.put("status", t.getStatus().getLabel());
            String loc = t.getLocation() == null ? "" : t.getLocation();
            r.put("location", loc.startsWith("In transit to ") ? "To " + loc.substring(14) : loc);   // keeps the column on one line
            r.put("certDue", t.getCertDue().format(DATE));
            r.put("flag", t.isCertExpired() ? "EXPIRED" : t.isCertExpiringSoon() ? t.getCertDaysLeft() + " days left" : (t.isReady() ? "Ready" : ""));
            rows.add(r);
        }
        return pdf("readiness_report", p, new JRMapCollectionDataSource(rows));
    }

    private byte[] pdf(String name, Map<String, Object> params, net.sf.jasperreports.engine.JRDataSource data) {
        try {
            JasperPrint print = JasperFillManager.fillReport(report(name), params, data);
            return JasperExportManager.exportReportToPdf(print);
        } catch (JRException e) {
            throw new IllegalStateException("Could not build the " + name + " PDF", e);
        }
    }

    private JasperReport report(String name) {
        return compiled.computeIfAbsent(name, n -> {
            try (InputStream in = getClass().getResourceAsStream("/reports/" + n + ".jrxml")) {
                if (in == null) throw new IllegalStateException("Missing report layout " + n + ".jrxml");
                return JasperCompileManager.compileReport(in);
            } catch (Exception e) {
                throw new IllegalStateException("Could not compile " + n + ".jrxml", e);
            }
        });
    }

    /** File name for a download, for example TRF-00007.pdf or tool-readiness-2026-12-25.pdf. */
    public String readinessFileName() {
        return "tool-readiness-" + toolService.today() + ".pdf";
    }
}
