package com.nisakhantalib.tooltrack.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.nisakhantalib.tooltrack.model.Tool;
import com.nisakhantalib.tooltrack.testutil.TestDatabase;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import org.springframework.transaction.annotation.Transactional;

@SpringJUnitConfig(TestDatabase.class)
@Transactional
class DashboardAndReportTest {
    @Autowired DashboardService dashboard;
    @Autowired ToolService tools;
    @Autowired ReportService reports;
    @Autowired JdbcTemplate jdbc;

    @Test
    @SuppressWarnings("unchecked")
    void summaryCountsMatchTheSampleData() {
        Map<String, Object> s = dashboard.summary();
        assertEquals(24, s.get("totalTools"));
        assertEquals(Map.of("AVAILABLE", 11, "ON_JOB", 6, "IN_MAINTENANCE", 5, "IN_TRANSIT", 2), s.get("byStatus"));
        assertEquals(2, s.get("expiredCount"));                 // MWD-2215 and JAR-4417
        assertEquals(1, s.get("lateTransfers"));                // PCE-7014
        assertEquals(5, ((List<Map<String, Object>>) s.get("perBase")).size());
        assertEquals(6, ((Map<String, Integer>) s.get("completedByMonth")).size());

        long readyTools = tools.list(null, null, null, null).stream().filter(Tool::isReady).count();
        assertEquals(readyTools, ((Number) s.get("ready")).longValue());
    }

    @Test
    void readinessGoesUpWhenAnExpiredToolIsRecertified() {
        long before = (Long) dashboard.summary().get("readinessPercent");
        int id = TestDatabase.toolId(jdbc, "MWD-2215");
        jdbc.update("UPDATE tool SET cert_due = ? WHERE id = ?", java.sql.Date.valueOf(java.time.LocalDate.now().plusDays(365)), id);
        long after = (Long) dashboard.summary().get("readinessPercent");
        assertTrue(after > before, before + " -> " + after);
    }

    @Test
    void transferNoteIsAPdf() {
        byte[] pdf = reports.transferNote(1);
        assertTrue(pdf.length > 1000);
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
    }

    @Test
    void readinessReportIsAPdf() {
        byte[] pdf = reports.readinessReport();
        assertEquals("%PDF", new String(pdf, 0, 4, StandardCharsets.US_ASCII));
        assertTrue(reports.readinessFileName().endsWith(".pdf"));
    }
}
