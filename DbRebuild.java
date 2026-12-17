import java.sql.*;

public class DbRebuild {
    public static void main(String[] args) throws Exception {
        // Connect to the server without selecting a schema so we can drop/recreate the database.
        String serverUrl = "jdbc:mysql://127.0.0.1:3306/?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai";
        try (Connection c = DriverManager.getConnection(serverUrl, "root", "030913")) {
            System.out.println("== connected as ==");
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SELECT CURRENT_USER(), VERSION()")) {
                r.next();
                System.out.println("CURRENT_USER=" + r.getString(1) + "  VERSION=" + r.getString(2));
            }

            System.out.println("\n== databases before ==");
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SHOW DATABASES LIKE 'shuttle_demo'")) {
                System.out.println(r.next() ? "shuttle_demo EXISTS" : "shuttle_demo absent");
            }

            System.out.println("== dropping database ==");
            try (Statement s = c.createStatement()) {
                s.executeUpdate("DROP DATABASE IF EXISTS shuttle_demo");
                System.out.println("DROP DATABASE done");
            }

            System.out.println("== creating database ==");
            try (Statement s = c.createStatement()) {
                s.executeUpdate("CREATE DATABASE shuttle_demo DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci");
                System.out.println("CREATE DATABASE done");
            }

            System.out.println("\n== verify: tables in fresh schema ==");
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='shuttle_demo'")) {
                r.next();
                int n = r.getInt(1);
                System.out.println("table count = " + n + (n == 0 ? "  (empty, ready for Flyway)" : "  (UNEXPECTED)"));
            }

            System.out.println("\n== charset/collation ==");
            try (Statement s = c.createStatement();
                 ResultSet r = s.executeQuery("SELECT default_character_set_name, default_collation_name FROM information_schema.schemata WHERE schema_name='shuttle_demo'")) {
                r.next();
                System.out.println("charset=" + r.getString(1) + "  collation=" + r.getString(2));
            }
        }
        System.out.println("\nREBUILD_OK");
    }
}
