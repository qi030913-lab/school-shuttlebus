package com.example.shuttle.repository;

import com.example.shuttle.model.DriverSession;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.List;

@Repository
public class DriverSessionRepository {
    private final JdbcTemplate jdbcTemplate;

    public DriverSessionRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public DriverSession findValidByToken(String token) {
        String sql = """
                SELECT open_id, vehicle_id, expire_at
                FROM driver_login_session
                WHERE login_token_hash = ? AND expire_at > NOW()
                LIMIT 1
                """;
        List<DriverSession> list = jdbcTemplate.query(sql, this::mapRow, hashToken(token));
        return list.isEmpty() ? null : list.get(0);
    }

    public DriverSession findByOpenId(String openId) {
        String sql = """
                SELECT open_id, vehicle_id, expire_at
                FROM driver_login_session
                WHERE open_id = ?
                LIMIT 1
                """;
        List<DriverSession> list = jdbcTemplate.query(sql, this::mapRow, openId);
        return list.isEmpty() ? null : list.get(0);
    }

    public int updateSessionByOpenId(String token, String openId, String vehicleId, LocalDateTime expireAt) {
        String sql = """
                UPDATE driver_login_session
                SET login_token_hash = ?, vehicle_id = ?, expire_at = ?, updated_at = NOW()
                WHERE open_id = ?
                """;
        return jdbcTemplate.update(sql, hashToken(token), vehicleId, expireAt, openId);
    }

    public void insertSession(String token, String openId, String vehicleId, LocalDateTime expireAt) {
        String sql = """
                INSERT INTO driver_login_session(login_token_hash, open_id, vehicle_id, expire_at)
                VALUES (?, ?, ?, ?)
                """;
        jdbcTemplate.update(sql, hashToken(token), openId, vehicleId, expireAt);
    }

    public int deleteByToken(String token) {
        return jdbcTemplate.update("DELETE FROM driver_login_session WHERE login_token_hash = ?", hashToken(token));
    }

    private DriverSession mapRow(ResultSet rs, int rowNum) throws SQLException {
        DriverSession session = new DriverSession();
        session.setOpenId(rs.getString("open_id"));
        session.setVehicleId(rs.getString("vehicle_id"));
        if (rs.getTimestamp("expire_at") != null) {
            session.setExpireAt(rs.getTimestamp("expire_at").toLocalDateTime());
        }
        return session;
    }

    private String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 不可用", ex);
        }
    }
}
