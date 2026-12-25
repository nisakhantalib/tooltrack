package com.nisakhantalib.tooltrack.dao;

import com.nisakhantalib.tooltrack.model.Tool;
import com.nisakhantalib.tooltrack.model.ToolStatus;
import java.sql.Date;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** Tool queries. Each row also carries its open work order count and whether a transfer is waiting to ship. */
@Repository
public class ToolDao {
    private static final String SELECT =
        "SELECT t.id, t.serial_no, t.tool_type, t.category, t.base_id, b.code AS base_code, b.name AS base_name, "
        + "t.status, t.location, t.cert_due, t.last_service, "
        + "(SELECT COUNT(*) FROM work_order w WHERE w.tool_id = t.id AND w.status IN ('OPEN', 'IN_PROGRESS')) AS open_wo, "
        + "(SELECT COUNT(*) FROM transfer x WHERE x.tool_id = t.id AND x.status IN ('REQUESTED', 'APPROVED')) AS pending_transfers "
        + "FROM tool t JOIN base b ON b.id = t.base_id";

    private static final RowMapper<Tool> MAPPER = (rs, n) -> {
        Tool t = new Tool();
        t.setId(rs.getInt("id"));
        t.setSerialNo(rs.getString("serial_no"));
        t.setToolType(rs.getString("tool_type"));
        t.setCategory(rs.getString("category"));
        t.setBaseId(rs.getInt("base_id"));
        t.setBaseCode(rs.getString("base_code"));
        t.setBaseName(rs.getString("base_name"));
        t.setStatus(ToolStatus.valueOf(rs.getString("status")));
        t.setLocation(rs.getString("location"));
        t.setCertDue(rs.getDate("cert_due").toLocalDate());
        Date last = rs.getDate("last_service");
        if (last != null) t.setLastService(last.toLocalDate());
        t.setOpenWorkOrders(rs.getInt("open_wo"));
        t.setPendingTransfer(rs.getInt("pending_transfers") > 0);
        return t;
    };

    private final JdbcTemplate jdbc;

    public ToolDao(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** All filters are optional (null or blank skips one). The search matches serial number or tool type. */
    public List<Tool> find(ToolStatus status, Integer baseId, String category, String search) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (status != null) { sql.append(" AND t.status = ?"); params.add(status.name()); }
        if (baseId != null) { sql.append(" AND t.base_id = ?"); params.add(baseId); }
        if (category != null && !category.isBlank()) { sql.append(" AND t.category = ?"); params.add(category); }
        if (search != null && !search.isBlank()) {
            sql.append(" AND (LOWER(t.serial_no) LIKE ? OR LOWER(t.tool_type) LIKE ?)");
            String like = "%" + search.trim().toLowerCase() + "%";
            params.add(like);
            params.add(like);
        }
        sql.append(" ORDER BY t.serial_no");
        return jdbc.query(sql.toString(), MAPPER, params.toArray());
    }

    public Optional<Tool> findById(int id) {
        return jdbc.query(SELECT + " WHERE t.id = ?", MAPPER, id).stream().findFirst();
    }

    public List<String> categories() {
        return jdbc.queryForList("SELECT DISTINCT category FROM tool ORDER BY category", String.class);
    }

    public boolean serialExists(String serialNo) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM tool WHERE serial_no = ?", Integer.class, serialNo);
        return n != null && n > 0;
    }

    /** Adds a tool to the register as available at its base. Returns the new id. */
    public int insert(String serialNo, String toolType, String category, int baseId, LocalDate certDue, LocalDate lastService) {
        org.springframework.jdbc.support.GeneratedKeyHolder keys = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                "INSERT INTO tool (serial_no, tool_type, category, base_id, status, cert_due, last_service) VALUES (?, ?, ?, ?, 'AVAILABLE', ?, ?)",
                new String[] {"id"});
            ps.setString(1, serialNo);
            ps.setString(2, toolType);
            ps.setString(3, category);
            ps.setInt(4, baseId);
            ps.setDate(5, Date.valueOf(certDue));
            ps.setDate(6, lastService == null ? null : Date.valueOf(lastService));
            return ps;
        }, keys);
        return keys.getKey().intValue();
    }

    public void updateStatus(int id, ToolStatus status, String location) {
        jdbc.update("UPDATE tool SET status = ?, location = ? WHERE id = ?", status.name(), location, id);
    }

    public void moveToBase(int id, int baseId) {
        jdbc.update("UPDATE tool SET base_id = ?, status = 'AVAILABLE', location = NULL WHERE id = ?", baseId, id);
    }

    public void updateCertificate(int id, LocalDate certDue, LocalDate lastService) {
        jdbc.update("UPDATE tool SET cert_due = ?, last_service = ? WHERE id = ?", Date.valueOf(certDue), Date.valueOf(lastService), id);
    }
}
