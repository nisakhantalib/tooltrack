package com.nisakhantalib.tooltrack.config;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.logging.Logger;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Sample data for the demo deployments.
 * <ul>
 *   <li>H2 (local demo, Docker, CI): loads schema.sql and seed.sql into the empty in-memory database at start-up.</li>
 *   <li>PostgreSQL with DEMO_RESET=daily (the online demo): reloads the sample data once a day, so the
 *       certificate dates (written relative to "today") stay meaningful and visitors' changes are cleared.
 *       Several copies of the app may start at once, so a Postgres advisory lock lets only one load the data.</li>
 * </ul>
 * schema.sql and seed.sql are written for MySQL; toH2 and toPostgres convert the few MySQL-only parts.
 * Does nothing for MySQL, or for PostgreSQL without DEMO_RESET.
 */
public final class DemoData {
    private static final Logger LOG = Logger.getLogger(DemoData.class.getName());
    private static final long LOCK_ID = 4_242_001L;
    /** Raise this when schema.sql or seed.sql changes, so the live demo reloads the same day instead of tomorrow. */
    static final int DATA_VERSION = 2;

    private DemoData() { }

    public static void loadIfDemo(JdbcTemplate jdbc, String url, String demoReset) {
        if (url.startsWith("jdbc:h2:")) {
            Integer tables = jdbc.queryForObject(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE LOWER(TABLE_NAME) = 'tool'", Integer.class);
            if (tables != null && tables > 0) return;
            run(jdbc, "/db/schema.sql");
            run(jdbc, "/db/seed.sql");
            LOG.info("Demo database loaded with sample data");
        } else if (url.startsWith("jdbc:postgresql:") && "daily".equalsIgnoreCase(demoReset)) {
            reloadPostgresIfStale(jdbc);
        }
    }

    /**
     * In one transaction, under an advisory lock so only one copy of the app does it: if the data wasn't loaded
     * today, or was loaded from an older version of the schema, drop it and load it again.
     */
    static void reloadPostgresIfStale(JdbcTemplate jdbc) {
        jdbc.execute((ConnectionCallback<Void>) con -> {
            boolean auto = con.getAutoCommit();
            con.setAutoCommit(false);
            try (Statement st = con.createStatement()) {
                st.execute("SELECT pg_advisory_xact_lock(" + LOCK_ID + ")");
                boolean fresh = false;
                try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM information_schema.columns "
                        + "WHERE table_name = 'demo_meta' AND column_name = 'version'")) {
                    if (rs.next() && rs.getInt(1) > 0) {
                        try (ResultSet r2 = st.executeQuery("SELECT COUNT(*) FROM demo_meta WHERE loaded_on = CURRENT_DATE AND version = " + DATA_VERSION)) {
                            fresh = r2.next() && r2.getInt(1) > 0;
                        }
                    }
                }
                if (!fresh) {
                    st.execute("DROP TABLE IF EXISTS tool_event, work_order, transfer, tool, base, app_user, sign_in_log, demo_meta CASCADE");
                    for (String sql : statements(toPostgres(read("/db/schema.sql")))) st.execute(sql);
                    for (String sql : statements(toPostgres(read("/db/seed.sql")))) st.execute(sql);
                    st.execute("CREATE TABLE demo_meta (loaded_on DATE NOT NULL, version INT NOT NULL)");
                    st.execute("INSERT INTO demo_meta (loaded_on, version) VALUES (CURRENT_DATE, " + DATA_VERSION + ")");
                    LOG.info("Demo data reloaded in PostgreSQL");
                }
                con.commit();
            } catch (Exception e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(auto);
            }
            return null;
        });
    }

    /** Runs a script as written, for MySQL and MariaDB, which understand its DATE_ADD syntax. */
    public static void runNative(JdbcTemplate jdbc, String resource) {
        for (String statement : statements(read(resource))) jdbc.execute(statement);
    }

    public static void run(JdbcTemplate jdbc, String resource) {
        for (String statement : statements(toH2(read(resource)))) jdbc.execute(statement);
    }

    /** A statement ends with ";" at the end of a line, so a ";" inside a text value doesn't split it. */
    static java.util.List<String> statements(String sql) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (String s : sql.split(";\\s*(\\r?\\n|$)")) if (!s.isBlank()) out.add(s);
        return out;
    }

    /** DATE_ADD(CURDATE(), INTERVAL -3 DAY) -> DATEADD(DAY, -3, CURRENT_DATE); NOW() -> CURRENT_TIMESTAMP. */
    public static String toH2(String sql) {
        return stripComments(sql)
            .replaceAll("DATE_ADD\\(CURDATE\\(\\), INTERVAL (-?\\d+) DAY\\)", "DATEADD(DAY, $1, CURRENT_DATE)")
            .replaceAll("DATE_ADD\\(NOW\\(\\), INTERVAL (-?\\d+) DAY\\)", "DATEADD(DAY, $1, CURRENT_TIMESTAMP)");
    }

    /** AUTO_INCREMENT -> identity column; DATE_ADD(CURDATE(), INTERVAL -3 DAY) -> (CURRENT_DATE + -3). */
    public static String toPostgres(String sql) {
        return stripComments(sql)
            .replace("INT AUTO_INCREMENT PRIMARY KEY", "INT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY")
            .replaceAll("DATE_ADD\\(CURDATE\\(\\), INTERVAL (-?\\d+) DAY\\)", "(CURRENT_DATE + $1)")
            .replaceAll("DATE_ADD\\(NOW\\(\\), INTERVAL (-?\\d+) DAY\\)", "(LOCALTIMESTAMP + INTERVAL '$1 day')");
    }

    private static String stripComments(String sql) {
        return sql.replaceAll("(?m)^--.*$", "");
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
