package com.nisakhantalib.tooltrack.dao;

import com.nisakhantalib.tooltrack.model.Priority;
import com.nisakhantalib.tooltrack.model.WorkOrder;
import com.nisakhantalib.tooltrack.model.WorkOrderStatus;
import com.nisakhantalib.tooltrack.model.WorkOrderType;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

@Repository
public class WorkOrderDao {
    private static final String FROM =
        " FROM work_order w JOIN tool t ON t.id = w.tool_id JOIN base b ON b.id = t.base_id";
    private static final String SELECT =
        "SELECT w.*, t.serial_no, t.tool_type, b.name AS base_name" + FROM;

    private static final RowMapper<WorkOrder> MAPPER = (rs, n) -> {
        WorkOrder w = new WorkOrder();
        w.setId(rs.getInt("id"));
        w.setToolId(rs.getInt("tool_id"));
        w.setToolSerial(rs.getString("serial_no"));
        w.setToolType(rs.getString("tool_type"));
        w.setBaseName(rs.getString("base_name"));
        w.setType(WorkOrderType.valueOf(rs.getString("type")));
        w.setTitle(rs.getString("title"));
        w.setDescription(rs.getString("description"));
        w.setPriority(Priority.valueOf(rs.getString("priority")));
        w.setStatus(WorkOrderStatus.valueOf(rs.getString("status")));
        w.setAssignee(rs.getString("assignee"));
        w.setDueDate(rs.getDate("due_date").toLocalDate());
        w.setCreatedAt(rs.getTimestamp("created_at").toLocalDateTime());
        Timestamp done = rs.getTimestamp("completed_at");
        if (done != null) w.setCompletedAt(done.toLocalDateTime());
        return w;
    };

    private final JdbcTemplate jdbc;

    public WorkOrderDao(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Filters are optional. "open" limits to OPEN and IN_PROGRESS. Use limit 0 for no paging. */
    public List<WorkOrder> find(WorkOrderStatus status, boolean openOnly, WorkOrderType type, Integer toolId,
                                String search, int limit, int offset) {
        List<Object> params = new ArrayList<>();
        String where = where(status, openOnly, type, toolId, search, params);
        String sql = SELECT + where + " ORDER BY CASE WHEN w.status IN ('OPEN', 'IN_PROGRESS') THEN 0 ELSE 1 END, "
            + "CASE WHEN w.status IN ('OPEN', 'IN_PROGRESS') THEN w.due_date END, w.completed_at DESC, w.id DESC";
        if (limit > 0) {
            sql += " LIMIT ? OFFSET ?";
            params.add(limit);
            params.add(offset);
        }
        return jdbc.query(sql, MAPPER, params.toArray());
    }

    public int count(WorkOrderStatus status, boolean openOnly, WorkOrderType type, Integer toolId, String search) {
        List<Object> params = new ArrayList<>();
        String where = where(status, openOnly, type, toolId, search, params);
        Integer n = jdbc.queryForObject("SELECT COUNT(*)" + FROM + where, Integer.class, params.toArray());
        return n == null ? 0 : n;
    }

    private static String where(WorkOrderStatus status, boolean openOnly, WorkOrderType type, Integer toolId,
                                String search, List<Object> params) {
        StringBuilder sql = new StringBuilder(" WHERE 1 = 1");
        if (status != null) { sql.append(" AND w.status = ?"); params.add(status.name()); }
        if (openOnly) sql.append(" AND w.status IN ('OPEN', 'IN_PROGRESS')");
        if (type != null) { sql.append(" AND w.type = ?"); params.add(type.name()); }
        if (toolId != null) { sql.append(" AND w.tool_id = ?"); params.add(toolId); }
        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(w.title) LIKE ? OR LOWER(t.serial_no) LIKE ? OR LOWER(w.assignee) LIKE ?)");
            String like = "%" + search.trim().toLowerCase() + "%";
            params.add(like);
            params.add(like);
            params.add(like);
        }
        return sql.toString();
    }

    public Optional<WorkOrder> findById(int id) {
        return jdbc.query(SELECT + " WHERE w.id = ?", MAPPER, id).stream().findFirst();
    }

    public int insert(WorkOrder w) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                "INSERT INTO work_order (tool_id, type, title, description, priority, status, assignee, due_date) "
                + "VALUES (?, ?, ?, ?, ?, 'OPEN', ?, ?)", new String[] {"id"});
            ps.setInt(1, w.getToolId());
            ps.setString(2, w.getType().name());
            ps.setString(3, w.getTitle());
            ps.setString(4, w.getDescription());
            ps.setString(5, w.getPriority().name());
            ps.setString(6, w.getAssignee());
            ps.setDate(7, Date.valueOf(w.getDueDate()));
            return ps;
        }, keys);
        return keys.getKey().intValue();
    }

    public void updateStatus(int id, WorkOrderStatus status) {
        if (status == WorkOrderStatus.DONE) {
            jdbc.update("UPDATE work_order SET status = ?, completed_at = CURRENT_TIMESTAMP WHERE id = ?", status.name(), id);
        } else {
            jdbc.update("UPDATE work_order SET status = ? WHERE id = ?", status.name(), id);
        }
    }

    public int countOpenForTool(int toolId) {
        Integer n = jdbc.queryForObject(
            "SELECT COUNT(*) FROM work_order WHERE tool_id = ? AND status IN ('OPEN', 'IN_PROGRESS')", Integer.class, toolId);
        return n == null ? 0 : n;
    }
}
