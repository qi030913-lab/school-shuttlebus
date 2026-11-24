package com.example.shuttle.repository;

import com.example.shuttle.model.VehicleLocation;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

@Repository
public class VehicleLocationRepository {

    private final JdbcTemplate jdbcTemplate;

    public VehicleLocationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public VehicleLocation findByVehicleId(String vehicleId) {
        String sql = baseSelect() + " WHERE vr.vehicle_id = ? LIMIT 1";
        List<VehicleLocation> list = jdbcTemplate.query(sql, this::mapVehicle, vehicleId);
        return list.isEmpty() ? null : list.get(0);
    }

    public String findStatusByVehicleId(String vehicleId) {
        String sql = "SELECT status FROM vehicle_runtime WHERE vehicle_id = ? LIMIT 1";
        List<String> list = jdbcTemplate.query(sql, (rs, rowNum) -> rs.getString("status"), vehicleId);
        return list.isEmpty() ? null : list.get(0);
    }

    public List<VehicleLocation> findAll() {
        String sql = baseSelect() + " ORDER BY vr.vehicle_id";
        return jdbcTemplate.query(sql, this::mapVehicle);
    }

    public List<VehicleLocation> findByRouteId(String routeId) {
        String sql = baseSelect() + " WHERE vr.route_id = ? ORDER BY vr.vehicle_id";
        return jdbcTemplate.query(sql, this::mapVehicle, routeId);
    }

    public void upsertRuntime(String vehicleId, String routeId, String driverName,
                              Double latitude, Double longitude, Double speed,
                              String status) {
        String sql = """
                INSERT INTO vehicle_runtime(
                    vehicle_id, route_id, driver_name, latitude, longitude, speed, status, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, NOW())
                ON DUPLICATE KEY UPDATE
                    route_id = VALUES(route_id),
                    driver_name = VALUES(driver_name),
                    latitude = VALUES(latitude),
                    longitude = VALUES(longitude),
                    speed = VALUES(speed),
                    status = VALUES(status),
                    updated_at = NOW()
                """;
        jdbcTemplate.update(sql, vehicleId, routeId, driverName, latitude, longitude, speed, status);
    }

    public int updateLocationIfRunning(String vehicleId, String routeId, String driverName,
                                       Double latitude, Double longitude, Double speed) {
        String sql = """
                UPDATE vehicle_runtime
                SET route_id = ?, driver_name = ?, latitude = ?, longitude = ?, speed = ?, updated_at = NOW()
                WHERE vehicle_id = ? AND status = 'RUNNING'
                """;
        return jdbcTemplate.update(sql, routeId, driverName, latitude, longitude, speed, vehicleId);
    }

    public void insertHistory(String vehicleId, String routeId, Double latitude, Double longitude, Double speed) {
        if (latitude == null || longitude == null) {
            return;
        }

        String sql = """
                INSERT INTO vehicle_location_history(vehicle_id, route_id, latitude, longitude, speed, report_time)
                VALUES (?, ?, ?, ?, ?, NOW())
                """;
        jdbcTemplate.update(sql, vehicleId, routeId, latitude, longitude, speed);
    }

    private String baseSelect() {
        return """
                SELECT vr.vehicle_id, vr.driver_name, vr.route_id, ri.route_name,
                       vr.latitude, vr.longitude, vr.speed, vr.status, vr.updated_at
                FROM vehicle_runtime vr
                LEFT JOIN route_info ri ON vr.route_id = ri.route_id
                """;
    }

    private VehicleLocation mapVehicle(ResultSet rs, int rowNum) throws SQLException {
        VehicleLocation vehicle = new VehicleLocation();
        vehicle.setVehicleId(rs.getString("vehicle_id"));
        vehicle.setDriverName(rs.getString("driver_name"));
        vehicle.setRouteId(rs.getString("route_id"));
        vehicle.setRouteName(rs.getString("route_name"));
        vehicle.setLatitude(getNullableDouble(rs, "latitude"));
        vehicle.setLongitude(getNullableDouble(rs, "longitude"));
        vehicle.setSpeed(getNullableDouble(rs, "speed"));
        vehicle.setStatus(rs.getString("status"));
        if (rs.getTimestamp("updated_at") != null) {
            vehicle.setUpdateTime(rs.getTimestamp("updated_at").toLocalDateTime());
        }
        return vehicle;
    }

    private Double getNullableDouble(ResultSet rs, String column) throws SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }
}
