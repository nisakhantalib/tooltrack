package com.nisakhantalib.tooltrack.dao;

import com.nisakhantalib.tooltrack.model.ToolEvent;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** The audit trail: every dispatch, return, transfer and maintenance step is written here. */
@Repository
public class EventDao {
    private static final String SELECT =
        "SELECT e.id, e.tool_id, t.serial_no, e.event_time, e.event_type, e.description, e.actor "
        + "FROM tool_event e JOIN tool t ON t.id = e.tool_id";
    private static final RowMapper<ToolEvent> MAPPER = (rs, n) -> new ToolEvent(rs.getInt("id"), rs.getInt("tool_id"),
        rs.getString("serial_no"), rs.getTimestamp("event_time").toLocalDateTime(), rs.getString("event_type"),
        rs.getString("description"), rs.getString("actor"));

    private final JdbcTemplate jdbc;

    public EventDao(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public void insert(int toolId, String type, String description, String actor) {
        jdbc.update("INSERT INTO tool_event (tool_id, event_type, description, actor) VALUES (?, ?, ?, ?)",
            toolId, type, description, actor);
    }

    public List<ToolEvent> findByTool(int toolId) {
        return jdbc.query(SELECT + " WHERE e.tool_id = ? ORDER BY e.event_time DESC, e.id DESC", MAPPER, toolId);
    }

    /** The activity log, newest first. Every filter is optional; from and to are inclusive days. */
    public List<ToolEvent> search(String actor, String type, java.time.LocalDate from, java.time.LocalDate to, int limit) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1 = 1");
        List<Object> params = new java.util.ArrayList<>();
        if (actor != null && !actor.isBlank()) { sql.append(" AND e.actor = ?"); params.add(actor); }
        if (type != null && !type.isBlank()) { sql.append(" AND e.event_type = ?"); params.add(type); }
        if (from != null) { sql.append(" AND e.event_time >= ?"); params.add(java.sql.Timestamp.valueOf(from.atStartOfDay())); }
        if (to != null) { sql.append(" AND e.event_time < ?"); params.add(java.sql.Timestamp.valueOf(to.plusDays(1).atStartOfDay())); }
        sql.append(" ORDER BY e.event_time DESC, e.id DESC LIMIT ?");
        params.add(limit);
        return jdbc.query(sql.toString(), MAPPER, params.toArray());
    }

    public List<String> actors() {
        return jdbc.queryForList("SELECT DISTINCT actor FROM tool_event ORDER BY actor", String.class);
    }

    public List<String> types() {
        return jdbc.queryForList("SELECT DISTINCT event_type FROM tool_event ORDER BY event_type", String.class);
    }

    public List<ToolEvent> recent(int limit) {
        return jdbc.query(SELECT + " ORDER BY e.event_time DESC, e.id DESC LIMIT ?", MAPPER, limit);
    }
}
