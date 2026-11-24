package com.example.shuttle.repository;

import com.example.shuttle.model.DriverAccount;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class DriverAccountRepository {
    private static final String BASE_SELECT = """
            SELECT da.open_id, da.driver_name, da.phone, da.phone_lookup_hash,
                   da.vehicle_id, da.route_id, da.enabled,
                   da.pairing_code_hash, ri.route_name
            FROM driver_account da
            LEFT JOIN route_info ri ON da.route_id = ri.route_id
            """;

    private final JdbcTemplate jdbcTemplate;

    public DriverAccountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public DriverAccount findByOpenId(String openId) {
        if (openId == null || openId.isBlank()) {
            return null;
        }
        String sql = BASE_SELECT + " WHERE da.open_id = ? LIMIT 1";
        List<DriverAccount> list = jdbcTemplate.query(sql, this::mapRow, openId);
        return list.isEmpty() ? null : list.get(0);
    }

    public DriverAccount findByVehicleId(String vehicleId) {
        String sql = BASE_SELECT + " WHERE da.vehicle_id = ? LIMIT 1";
        List<DriverAccount> list = jdbcTemplate.query(sql, this::mapRow, vehicleId);
        return list.isEmpty() ? null : list.get(0);
    }

    public DriverAccount findByPhoneLookupHash(String phoneLookupHash) {
        if (phoneLookupHash == null || phoneLookupHash.isBlank()) {
            return null;
        }
        String sql = BASE_SELECT + " WHERE da.phone_lookup_hash = ? LIMIT 1";
        List<DriverAccount> list = jdbcTemplate.query(sql, this::mapRow, phoneLookupHash);
        return list.isEmpty() ? null : list.get(0);
    }

    public int bindOpenIdIfAbsent(String openId, String vehicleId) {
        String sql = """
                UPDATE driver_account
                SET open_id = ?, pairing_code_hash = NULL, updated_at = NOW()
                WHERE vehicle_id = ? AND (open_id IS NULL OR open_id = '')
                """;
        return jdbcTemplate.update(sql, openId, vehicleId);
    }

    public int bindOpenIdByPhoneIfAbsent(String openId, String phoneLookupHash) {
        String sql = """
                UPDATE driver_account
                SET open_id = ?, pairing_code_hash = NULL, updated_at = NOW()
                WHERE phone_lookup_hash = ? AND (open_id IS NULL OR open_id = '')
                """;
        return jdbcTemplate.update(sql, openId, phoneLookupHash);
    }

    private DriverAccount mapRow(ResultSet rs, int rowNum) throws SQLException {
        DriverAccount account = new DriverAccount();
        account.setOpenId(rs.getString("open_id"));
        account.setDriverName(rs.getString("driver_name"));
        account.setPhone(rs.getString("phone"));
        account.setPhoneLookupHash(rs.getString("phone_lookup_hash"));
        account.setVehicleId(rs.getString("vehicle_id"));
        account.setRouteId(rs.getString("route_id"));
        account.setRouteName(rs.getString("route_name"));
        account.setEnabled(rs.getBoolean("enabled"));
        account.setPairingCodeHash(rs.getString("pairing_code_hash"));
        return account;
    }
}
