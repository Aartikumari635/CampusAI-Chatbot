
package collegeaichatbot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class AdminDAO {

    // Check whether an admin already exists
    public boolean adminExists() throws Exception {

        String sql = "SELECT COUNT(*) FROM users WHERE role = 'ADMIN'";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            return rs.next() && rs.getInt(1) > 0;
        }
    }

    // Create the first admin only
    public boolean createFirstAdmin(
            String name, String email, String password) throws Exception {

        if (name == null || name.trim().isEmpty()
                || email == null || email.trim().isEmpty()
                || password == null || password.length() < 8) {
            return false;
        }

        try (Connection con = DatabaseConnection.getConnection()) {

            con.setAutoCommit(false);

            try {
                String checkSql =
                        "SELECT id FROM users WHERE role = 'ADMIN' FOR UPDATE";

                try (PreparedStatement check =
                        con.prepareStatement(checkSql);
                     ResultSet rs = check.executeQuery()) {

                    if (rs.next()) {
                        con.rollback();
                        return false;
                    }
                }

                String sql = """
                    INSERT INTO users
                    (full_name, email, password_hash, role, status, email_verified)
                    VALUES (?, ?, ?, 'ADMIN', 'ACTIVE', TRUE)
                    """;

                try (PreparedStatement ps = con.prepareStatement(sql)) {

                    ps.setString(1, name.trim());
                    ps.setString(2, email.trim().toLowerCase());
                    ps.setString(3, PasswordUtil.hashPassword(password));

                    boolean created = ps.executeUpdate() == 1;

                    con.commit();
                    return created;
                }

            } catch (Exception e) {
                con.rollback();
                throw e;
            } finally {
                con.setAutoCommit(true);
            }
        }
    }

    // Verify admin login
    public boolean loginAdmin(String email, String password)
            throws Exception {

        String sql = """
            SELECT password_hash
            FROM users
            WHERE email = ?
            AND role = 'ADMIN'
            AND status = 'ACTIVE'
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, email.trim().toLowerCase());

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return PasswordUtil.verifyPassword(
                            password, rs.getString("password_hash")
                    );
                }
            }
        }

        return false;
    }
}
