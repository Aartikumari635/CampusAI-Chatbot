
package collegeaichatbot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class UserDAO {

    public boolean emailExists(String email) throws Exception {
        String sql = "SELECT id FROM users WHERE email = ?";

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, email);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public List<String[]> getAllStudents() throws Exception {
        List<String[]> students = new ArrayList<>();

        String sql = """
            SELECT id, full_name, email, status, created_at, last_login
            FROM users
            WHERE role = 'STUDENT'
            ORDER BY created_at DESC
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                students.add(new String[]{
                    String.valueOf(rs.getLong("id")),
                    rs.getString("full_name"),
                    rs.getString("email"),
                    rs.getString("status"),
                    String.valueOf(rs.getTimestamp("created_at")),
                    String.valueOf(rs.getTimestamp("last_login"))
                });
            }
        }

        return students;
    }

    public boolean updateStudentStatus(long userId, String status)
            throws Exception {

        if (!status.equals("ACTIVE") && !status.equals("BLOCKED")) {
            throw new IllegalArgumentException("Invalid status");
        }

        String sql = """
            UPDATE users
            SET status = ?
            WHERE id = ? AND role = 'STUDENT'
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, status);
            ps.setLong(2, userId);

            return ps.executeUpdate() == 1;
        }
    }
}
