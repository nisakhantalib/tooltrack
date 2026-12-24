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
 */
@Configuration
@EnableTransactionManagement
@ComponentScan(basePackages = {"com.nisakhantalib.tooltrack.dao", "com.nisakhantalib.tooltrack.service"})
public class TestDatabase {
    private static final AtomicInteger COUNTER = new AtomicInteger();

    @Bean
    public DataSource dataSource() {
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName("org.h2.Driver");
        ds.setUrl("jdbc:h2:mem:tooltrack" + COUNTER.incrementAndGet() + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1");
        ds.setUsername("sa");
        return ds;
    }

    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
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
