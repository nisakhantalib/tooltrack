package com.nisakhantalib.tooltrack.dao;

import com.nisakhantalib.tooltrack.model.AppUser;
import com.nisakhantalib.tooltrack.model.Role;
import com.nisakhantalib.tooltrack.model.SignInRecord;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Sign-in accounts and the sign-in log. */
@Repository
public class UserDao {
    private static final RowMapper<AppUser> MAPPER = (rs, n) -> new AppUser(rs.getInt("id"), rs.getString("username"),
        rs.getString("full_name"), Role.valueOf(rs.getString("role")), rs.getString("password_hash"), rs.getBoolean("active"),
        rs.getInt("failed_logins"), time(rs.getTimestamp("locked_until")), time(rs.getTimestamp("last_login")));

    private final JdbcTemplate jdbc;

    public UserDao(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Optional<AppUser> findByUsername(String username) {
        return jdbc.query("SELECT * FROM app_user WHERE username = ?", MAPPER, username).stream().findFirst();
    }

    public List<AppUser> findAll() {
        return jdbc.query("SELECT * FROM app_user ORDER BY role, full_name", MAPPER);
    }

    /** One more wrong password; lockedUntil is set when this attempt reaches the limit, otherwise null. */
    public void recordFailure(int id, LocalDateTime lockedUntil) {
        jdbc.update("UPDATE app_user SET failed_logins = failed_logins + 1, locked_until = ? WHERE id = ?",
            lockedUntil == null ? null : Timestamp.valueOf(lockedUntil), id);
    }

    public void recordSuccess(int id, LocalDateTime when) {
        jdbc.update("UPDATE app_user SET failed_logins = 0, locked_until = NULL, last_login = ? WHERE id = ?", Timestamp.valueOf(when), id);
    }

    public void unlock(int id) {
        jdbc.update("UPDATE app_user SET failed_logins = 0, locked_until = NULL WHERE id = ?", id);
    }

    public void logSignIn(String username, String outcome, String ip, LocalDateTime when) {
        jdbc.update("INSERT INTO sign_in_log (username, event_time, outcome, ip_address) VALUES (?, ?, ?, ?)",
            username, Timestamp.valueOf(when), outcome, ip);
    }

    public List<SignInRecord> recentSignIns(int limit) {
        return jdbc.query("SELECT username, event_time, outcome, ip_address FROM sign_in_log ORDER BY event_time DESC, id DESC LIMIT ?",
            (rs, n) -> new SignInRecord(rs.getString("username"), rs.getTimestamp("event_time").toLocalDateTime(),
                rs.getString("outcome"), rs.getString("ip_address")), limit);
    }

    private static LocalDateTime time(Timestamp t) { return t == null ? null : t.toLocalDateTime(); }
}
