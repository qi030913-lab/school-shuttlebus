import java.sql.*;

public class DbInspect {
    public static void main(String[] args) throws Exception {
        String url = "jdbc:mysql://127.0.0.1:3306/shuttle_demo?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai";
        try (Connection c = DriverManager.getConnection(url, "root", "")) {
            System.out.println("== connected as ==");
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SELECT CURRENT_USER(), USER(), VERSION()")) {
                r.next();
                System.out.println("CURRENT_USER=" + r.getString(1) + "  CONNECTION_USER=" + r.getString(2) + "  VERSION=" + r.getString(3));
            }

            System.out.println("\n== tables ==");
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SELECT table_name, table_rows, ROUND(data_length/1024,1) AS kb FROM information_schema.tables WHERE table_schema='shuttle_demo' ORDER BY table_name")) {
                while (r.next()) {
                    System.out.println(r.getString(1) + "  approx_rows=" + r.getLong(2) + "  data_kb=" + r.getString(3));
                }
            }

            System.out.println("\n== exact row counts ==");
            String[] tables = {"route_info","driver_account","driver_login_session","vehicle_runtime","vehicle_location_history"};
            for (String t : tables) {
                try (Statement s = c.createStatement();
                     ResultSet r = s.executeQuery("SELECT COUNT(*) FROM `" + t + "`")) {
                    r.next();
                    System.out.println(t + " = " + r.getLong(1));
                } catch (SQLException e) {
                    System.out.println(t + " -> ERROR " + e.getMessage());
                }
            }

            System.out.println("\n== flyway_schema_history ==");
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SELECT installed_rank, type, version, description, script, success, installed_on FROM flyway_schema_history ORDER BY installed_rank")) {
                while (r.next()) {
                    System.out.printf("rank=%d type=%s version=%s desc=%s script=%s success=%s on=%s%n",
                            r.getInt(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5), r.getBoolean(6), r.getString(7));
                }
            } catch (SQLException e) {
                System.out.println("no flyway_schema_history: " + e.getMessage());
            }

            System.out.println("\n== driver_account rows ==");
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SELECT id, open_id, driver_name, phone, vehicle_id, route_id, enabled, pairing_code_hash IS NOT NULL AS has_pairing, phone_lookup_hash IS NOT NULL AS has_hash FROM driver_account ORDER BY id")) {
                while (r.next()) {
                    System.out.printf("id=%d openid=%s name=%s phone=%s vehicle=%s route=%s enabled=%d pairing=%d hash=%d%n",
                            r.getInt(1), r.getString(2), r.getString(3), r.getString(4), r.getString(5), r.getString(6), r.getInt(7), r.getInt(8), r.getInt(9));
                }
            }

            System.out.println("\n== login sessions ==");
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SELECT id, open_id, vehicle_id, expire_at FROM driver_login_session")) {
                while (r.next()) {
                    System.out.printf("id=%d openid=%s vehicle=%s expire=%s%n", r.getInt(1), r.getString(2), r.getString(3), r.getString(4));
                }
            }

            System.out.println("\n== SHOW CREATE TABLE driver_account (column check) ==");
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SHOW CREATE TABLE driver_account")) {
                r.next();
                System.out.println(r.getString(2));
            }
        }
    }
}
