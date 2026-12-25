package com.nisakhantalib.tooltrack.dao;

import com.nisakhantalib.tooltrack.model.Transfer;
import com.nisakhantalib.tooltrack.model.TransferStatus;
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
public class TransferDao {
    private static final String SELECT =
        "SELECT x.*, t.serial_no, t.tool_type, t.cert_due, fb.name AS from_name, tb.name AS to_name "
        + "FROM transfer x JOIN tool t ON t.id = x.tool_id "
        + "JOIN base fb ON fb.id = x.from_base_id JOIN base tb ON tb.id = x.to_base_id";

    private static final RowMapper<Transfer> MAPPER = (rs, n) -> {
        Transfer x = new Transfer();
        x.setId(rs.getInt("id"));
        x.setToolId(rs.getInt("tool_id"));
        x.setToolSerial(rs.getString("serial_no"));
        x.setToolType(rs.getString("tool_type"));
        x.setToolCertDue(rs.getDate("cert_due").toLocalDate());
        x.setFromBaseId(rs.getInt("from_base_id"));
        x.setFromBaseName(rs.getString("from_name"));
        x.setToBaseId(rs.getInt("to_base_id"));
        x.setToBaseName(rs.getString("to_name"));
        x.setStatus(TransferStatus.valueOf(rs.getString("status")));
        x.setRequestedBy(rs.getString("requested_by"));
        x.setRequestedAt(rs.getTimestamp("requested_at").toLocalDateTime());
        x.setApprovedBy(rs.getString("approved_by"));
        Timestamp approved = rs.getTimestamp("approved_at");
        if (approved != null) x.setApprovedAt(approved.toLocalDateTime());
        x.setEta(rs.getDate("eta").toLocalDate());
        Timestamp shipped = rs.getTimestamp("shipped_at");
        if (shipped != null) x.setShippedAt(shipped.toLocalDateTime());
        Timestamp received = rs.getTimestamp("received_at");
        if (received != null) x.setReceivedAt(received.toLocalDateTime());
        x.setNote(rs.getString("note"));
        return x;
    };

    private final JdbcTemplate jdbc;

    public TransferDao(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Transfer> find(TransferStatus status, Integer toolId) {
        StringBuilder sql = new StringBuilder(SELECT).append(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (status != null) { sql.append(" AND x.status = ?"); params.add(status.name()); }
        if (toolId != null) { sql.append(" AND x.tool_id = ?"); params.add(toolId); }
        sql.append(" ORDER BY x.requested_at DESC, x.id DESC");
        return jdbc.query(sql.toString(), MAPPER, params.toArray());
    }

    public Optional<Transfer> findById(int id) {
        return jdbc.query(SELECT + " WHERE x.id = ?", MAPPER, id).stream().findFirst();
    }

    public int insert(int toolId, int fromBaseId, int toBaseId, String requestedBy, java.time.LocalDate eta, String note) {
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement(
                "INSERT INTO transfer (tool_id, from_base_id, to_base_id, status, requested_by, eta, note) VALUES (?, ?, ?, 'REQUESTED', ?, ?, ?)",
                new String[] {"id"});
            ps.setInt(1, toolId);
            ps.setInt(2, fromBaseId);
            ps.setInt(3, toBaseId);
            ps.setString(4, requestedBy);
            ps.setDate(5, Date.valueOf(eta));
            ps.setString(6, note);
            return ps;
        }, keys);
        return keys.getKey().intValue();
    }

    public void markApproved(int id, String approver) {
        jdbc.update("UPDATE transfer SET status = 'APPROVED', approved_by = ?, approved_at = CURRENT_TIMESTAMP WHERE id = ?", approver, id);
    }

    public void markShipped(int id) {
        jdbc.update("UPDATE transfer SET status = 'SHIPPED', shipped_at = CURRENT_TIMESTAMP WHERE id = ?", id);
    }

    public void markReceived(int id) {
        jdbc.update("UPDATE transfer SET status = 'RECEIVED', received_at = CURRENT_TIMESTAMP WHERE id = ?", id);
    }

    public void markCancelled(int id) {
        jdbc.update("UPDATE transfer SET status = 'CANCELLED' WHERE id = ?", id);
    }
}
