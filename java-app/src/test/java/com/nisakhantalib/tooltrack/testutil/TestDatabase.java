package com.nisakhantalib.tooltrack.testutil;

import com.nisakhantalib.tooltrack.config.DemoData;
import java.time.Clock;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Spring configuration for the tests: the real DAOs and services on an in-memory H2 database in MySQL mode,
 * loaded from the same schema.sql and seed.sql that MySQL uses. Each test runs in a transaction that is
 * rolled back afterwards, so every test starts from the same sample data.
 * <p>
 * With TEST_DB_URL set (for example jdbc:mysql://localhost:3306/tooltrack_test), the same tests run on a real
 * MySQL or MariaDB database instead. GitHub Actions does this with a MySQL 8 service on every push.
 */
@Configuration
@EnableTransactionManagement
@ComponentScan(basePackages = {"com.nisakhantalib.tooltrack.dao", "com.nisakhantalib.tooltrack.service"})
public class TestDatabase {
    private static final AtomicInteger COUNTER = new AtomicInteger();

    static final String REAL_DB = System.getenv("TEST_DB_URL");
    static final String[] TABLES = {"tool_event", "work_order", "transfer", "tool", "base", "sign_in_log", "app_user"};

    @Bean
    public DataSource dataSource() {
        DriverManagerDataSource ds = new DriverManagerDataSource();
        if (REAL_DB != null && !REAL_DB.isBlank()) {
            ds.setDriverClassName("com.mysql.cj.jdbc.Driver");
            ds.setUrl(REAL_DB);
            ds.setUsername(System.getenv().getOrDefault("TEST_DB_USER", "root"));
            ds.setPassword(System.getenv().getOrDefault("TEST_DB_PASSWORD", ""));
            return ds;
        }
        ds.setDriverClassName("org.h2.Driver");
        ds.setUrl("jdbc:h2:mem:tooltrack" + COUNTER.incrementAndGet() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        ds.setUsername("sa");
        return ds;
    }

    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        if (REAL_DB != null && !REAL_DB.isBlank()) {
            // The real database keeps its tables between test classes: start each Spring context from scratch.
            jdbc.execute("SET FOREIGN_KEY_CHECKS = 0");
            for (String t : TABLES) jdbc.execute("DROP TABLE IF EXISTS " + t);
            jdbc.execute("SET FOREIGN_KEY_CHECKS = 1");
            DemoData.runNative(jdbc, "/db/schema.sql");
            DemoData.runNative(jdbc, "/db/seed.sql");
            return jdbc;
        }
        DemoData.run(jdbc, "/db/schema.sql");
        DemoData.run(jdbc, "/db/seed.sql");
        return jdbc;
    }

    @Bean
    public PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** Looks up a tool id by serial number, so tests read like the sample data. */
    public static int toolId(JdbcTemplate jdbc, String serial) {
        Integer id = jdbc.queryForObject("SELECT id FROM tool WHERE serial_no = ?", Integer.class, serial);
        if (id == null) throw new IllegalArgumentException(serial);
        return id;
    }
}
