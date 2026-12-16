
package collegeaichatbot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class StudentDAO {

    public boolean registerStudent(
            String name, String email, String password) throws Exception {

        if (name == null || email == null || password == null ||
            name.isBlank() || email.isBlank() || password.isBlank()) {
            return false;
        }

        String checkSql =
            "SELECT id FROM users WHERE email = ?";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement check = con.prepareStatement(checkSql)) {

            check.setString(1, email.trim().toLowerCase());

            try (ResultSet rs = check.executeQuery()) {
                if (rs.next()) {
                    return false;
                }
            }

            String sql = """
                INSERT INTO users
                (full_name, email, password_hash, role, status, email_verified)
                VALUES (?, ?, ?, 'STUDENT', 'ACTIVE', FALSE)
                """;

            try (PreparedStatement ps = con.prepareStatement(sql)) {
                ps.setString(1, name.trim());
                ps.setString(2, email.trim().toLowerCase());
                ps.setString(3, PasswordUtil.hashPassword(password));

                return ps.executeUpdate() == 1;
            }
        }
    }

    public long loginStudent(String email, String password)
            throws Exception {

        if (email == null || password == null ||
            email.isBlank() || password.isEmpty()) {
            return -1;
        }

        String sql = """
            SELECT id, password_hash
            FROM users
            WHERE email = ?
            AND role = 'STUDENT'
            AND status = 'ACTIVE'
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, email.trim().toLowerCase());

            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next() && PasswordUtil.verifyPassword(
                        password, rs.getString("password_hash"))) {

                    long userId = rs.getLong("id");

                    String updateSql =
                        "UPDATE users SET last_login = CURRENT_TIMESTAMP WHERE id = ?";

                    try (PreparedStatement update =
                            con.prepareStatement(updateSql)) {
                        update.setLong(1, userId);
                        update.executeUpdate();
                    }

                    return userId;
                }
            }
        }

        return -1;
    }
}
