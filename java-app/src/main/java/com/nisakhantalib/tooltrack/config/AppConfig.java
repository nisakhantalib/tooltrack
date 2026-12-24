package com.nisakhantalib.tooltrack.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.net.URI;
import java.time.Clock;
import java.util.logging.Logger;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * Root Spring configuration: database, transactions, and the DAO and service beans.
 * Settings come from environment variables, so passwords are never in the code.
 * <ul>
 *   <li>DATABASE_URL (or DATABASE_URL_UNPOOLED): a postgres://user:password@host/db address, as Vercel's
 *       Neon integration and most hosts provide it. Used first when present.</li>
 *   <li>Otherwise DB_URL, DB_USER, DB_PASSWORD: a JDBC address for MySQL/MariaDB, or H2 for the demo.</li>
 * </ul>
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

    /** JDBC address, user and password, worked out from the environment. */
    record Connection(String url, String user, String password) { }

    static Connection connection() {
        String pg = env("DATABASE_URL_UNPOOLED", env("DATABASE_URL", ""));
        if (pg.startsWith("postgres://") || pg.startsWith("postgresql://")) return fromPostgresUri(pg);
        return new Connection(env("DB_URL", "jdbc:mysql://localhost:3306/tooltrack"), env("DB_USER", "tooltrack"), env("DB_PASSWORD", ""));
    }

    /** postgres://alice:secret@ep-x.aws.neon.tech/neondb?sslmode=require  ->  jdbc:postgresql://ep-x.aws.neon.tech/neondb?sslmode=require */
    static Connection fromPostgresUri(String uri) {
        URI u = URI.create(uri.replaceFirst("^postgres(ql)?://", "http://"));
        String[] userInfo = u.getRawUserInfo() == null ? new String[] {"", ""} : u.getRawUserInfo().split(":", 2);
        String user = java.net.URLDecoder.decode(userInfo[0], java.nio.charset.StandardCharsets.UTF_8);
        String password = userInfo.length > 1 ? java.net.URLDecoder.decode(userInfo[1], java.nio.charset.StandardCharsets.UTF_8) : "";
        String host = u.getHost() + (u.getPort() > 0 ? ":" + u.getPort() : "");
        String query = u.getQuery() != null && u.getQuery().contains("sslmode=disable") ? "sslmode=disable" : "sslmode=require";
        // prepareThreshold=0 keeps statements unnamed, which connection poolers in front of Postgres handle safely
        return new Connection("jdbc:postgresql://" + host + u.getPath() + "?" + query + "&prepareThreshold=0", user, password);
    }

    static String driverFor(String url) {
        if (url.startsWith("jdbc:h2:")) return "org.h2.Driver";
        if (url.startsWith("jdbc:postgresql:")) return "org.postgresql.Driver";
        return "com.mysql.cj.jdbc.Driver";
    }

    /** A small HikariCP connection pool, so pages don't open a new database connection for every query. */
    @Bean(destroyMethod = "close")
    public DataSource dataSource() {
        Connection c = connection();
        HikariConfig cfg = new HikariConfig();
        cfg.setPoolName("tooltrack");
        cfg.setDriverClassName(driverFor(c.url()));
        cfg.setJdbcUrl(c.url());
        cfg.setUsername(c.user());
        cfg.setPassword(c.password());
        cfg.setMaximumPoolSize(Integer.parseInt(env("DB_POOL_SIZE", "5")));
        cfg.setMinimumIdle(0);            // scale to zero when idle (serverless hosts pause idle apps)
        cfg.setIdleTimeout(60_000);
        cfg.setMaxLifetime(300_000);
        cfg.setConnectionTimeout(15_000);
        LOG.info("Database " + c.url().replaceAll("//[^/@]*@", "//"));
        return new HikariDataSource(cfg);
    }

    @Bean
    public JdbcTemplate jdbcTemplate(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        DemoData.loadIfDemo(jdbc, connection().url(), env("DEMO_RESET", ""));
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
