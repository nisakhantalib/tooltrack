package com.nisakhantalib.tooltrack.web;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * For monitoring and the deployment check: 200 with "UP" when the app can query its database, 503 otherwise.
 * No sign-in needed and nothing sensitive in the answer.
 */
@RestController
public class HealthController {
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public HealthController(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        long start = System.nanoTime();
        boolean dbUp;
        try {
            dbUp = Integer.valueOf(1).equals(jdbc.queryForObject("SELECT 1", Integer.class));
        } catch (RuntimeException e) {
            dbUp = false;
        }
        body.put("status", dbUp ? "UP" : "DOWN");
        body.put("database", dbUp ? "UP" : "DOWN");
        body.put("databaseMillis", (System.nanoTime() - start) / 1_000_000);
        body.put("time", Instant.now(clock).toString());
        return ResponseEntity.status(dbUp ? 200 : 503).body(body);
    }
}
