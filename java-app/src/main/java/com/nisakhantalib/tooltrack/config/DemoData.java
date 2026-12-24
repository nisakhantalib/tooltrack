package com.nisakhantalib.tooltrack.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.logging.Logger;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * For the online demo, which runs on an in-memory H2 database: loads schema.sql and seed.sql at start-up.
 * The seed uses MySQL's DATE_ADD(CURDATE(), INTERVAL n DAY); this converts it to H2's DATEADD.
 * The same conversion is used by the tests. Does nothing for MySQL.
 */
public final class DemoData {
    private static final Logger LOG = Logger.getLogger(DemoData.class.getName());

    private DemoData() { }

    public static void loadIfDemo(JdbcTemplate jdbc, String url) {
        if (!url.startsWith("jdbc:h2:")) return;
        Integer tables = jdbc.queryForObject(
            "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE LOWER(TABLE_NAME) = 'tool'", Integer.class);
        if (tables != null && tables > 0) return;
        run(jdbc, "/db/schema.sql");
        run(jdbc, "/db/seed.sql");
        LOG.info("Demo database loaded with sample data");
    }

    public static void run(JdbcTemplate jdbc, String resource) {
        // A statement ends with ";" at the end of a line, so a ";" inside a text value doesn't split it.
        for (String statement : toH2(read(resource)).split(";\\s*(\\r?\\n|$)")) {
            if (!statement.isBlank()) jdbc.execute(statement);
        }
    }

    /** DATE_ADD(CURDATE(), INTERVAL -3 DAY) -> DATEADD(DAY, -3, CURRENT_DATE); NOW() -> CURRENT_TIMESTAMP. */
    public static String toH2(String sql) {
        return sql.replaceAll("(?m)^--.*$", "")
            .replaceAll("DATE_ADD\\(CURDATE\\(\\), INTERVAL (-?\\d+) DAY\\)", "DATEADD(DAY, $1, CURRENT_DATE)")
            .replaceAll("DATE_ADD\\(NOW\\(\\), INTERVAL (-?\\d+) DAY\\)", "DATEADD(DAY, $1, CURRENT_TIMESTAMP)");
    }

    private static String read(String resource) {
        try (InputStream in = DemoData.class.getResourceAsStream(resource)) {
            if (in == null) throw new IllegalStateException("Missing " + resource);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read " + resource, e);
        }
    }
}
