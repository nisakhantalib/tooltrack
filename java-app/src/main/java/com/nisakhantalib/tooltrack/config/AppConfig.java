package com.nisakhantalib.tooltrack.config;

import java.time.Clock;
import java.util.logging.Logger;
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
 * Root Spring configuration: database, transactions, and the DAO and service beans.
 * Settings come from environment variables, so passwords are never in the code:
 * DB_URL, DB_USER, DB_PASSWORD and API_KEY.
 */
@Configuration
@EnableTransactionManagement
@ComponentScan(basePackages = {"com.nisakhantalib.tooltrack.dao", "com.nisakhantalib.tooltrack.service"})
public class AppConfig {
    private static final Logger LOG = Logger.getLogger(AppConfig.class.getName());

    public static String env(String name, String fallback) {
        String v = System.getenv(name);
        return (v == null || v.isBlank()) ? fallback : v;
    }

    @Bean
    public DataSource dataSource() {
        String url = env("DB_URL", "jdbc:mysql://localhost:3306/tooltrack");
        DriverManagerDataSource ds = new DriverManagerDataSource();
        ds.setDriverClassName(url.startsWith("jdbc:h2:") ? "org.h2.Driver" : "com.mysql.cj.jdbc.Driver");
        ds.setUrl(url);
        ds.setUsername(env("DB_USER", "tooltrack"));
        ds.setPassword(env("DB_PASSWORD", ""));
        LOG.info("Database " + url);
        return ds;
    }

    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        DemoData.loadIfDemo(jdbc, env("DB_URL", ""));
        return jdbc;
    }

    @Bean
    public PlatformTransactionManager transactionManager(DataSource dataSource) {
        return new DataSourceTransactionManager(dataSource);
    }

    /** Injected into the services so tests can fix "today". */
    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}
