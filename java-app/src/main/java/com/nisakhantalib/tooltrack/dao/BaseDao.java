package com.nisakhantalib.tooltrack.dao;

import com.nisakhantalib.tooltrack.model.Base;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class BaseDao {
    private static final RowMapper<Base> MAPPER = (rs, n) ->
        new Base(rs.getInt("id"), rs.getString("code"), rs.getString("name"), rs.getString("state"));
    private final JdbcTemplate jdbc;

    public BaseDao(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Base> findAll() {
        return jdbc.query("SELECT id, code, name, state FROM base ORDER BY name", MAPPER);
    }

    public Optional<Base> findById(int id) {
        return jdbc.query("SELECT id, code, name, state FROM base WHERE id = ?", MAPPER, id).stream().findFirst();
    }
}
