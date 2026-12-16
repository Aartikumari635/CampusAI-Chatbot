
package collegeaichatbot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

public class AdminDashboardDAO {

    public int getStudentCount(String status) throws Exception {

        String sql;

        if (status == null) {
            sql = "SELECT COUNT(*) FROM users WHERE role = 'STUDENT'";
        } else {
            sql = "SELECT COUNT(*) FROM users WHERE role = 'STUDENT' AND status = ?";
        }

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            if (status != null) {
                ps.setString(1, status);
            }

            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public List<String[]> getStudentChats(long userId) throws Exception {

        List<String[]> chats = new ArrayList<>();

        String sql = """
            SELECT cs.id, cs.title, cs.created_at, cs.updated_at
            FROM chat_sessions cs
            JOIN users u ON u.id = cs.user_id
            WHERE cs.user_id = ? AND u.role = 'STUDENT'
            ORDER BY cs.updated_at DESC
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setLong(1, userId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    chats.add(new String[]{
                        String.valueOf(rs.getLong("id")),
                        rs.getString("title"),
                        String.valueOf(rs.getTimestamp("created_at")),
                        String.valueOf(rs.getTimestamp("updated_at"))
                    });
                }
            }
        }

        return chats;
    }

    public List<String[]> getChatMessages(long sessionId) throws Exception {

        List<String[]> messages = new ArrayList<>();

        String sql = """
            SELECT cm.sender, cm.message, cm.created_at
            FROM chat_messages cm
            JOIN chat_sessions cs ON cs.id = cm.session_id
            JOIN users u ON u.id = cs.user_id
            WHERE cs.id = ? AND u.role = 'STUDENT'
            ORDER BY cm.created_at ASC
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setLong(1, sessionId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {
                    messages.add(new String[]{
                        rs.getString("sender"),
                        rs.getString("message"),
                        String.valueOf(rs.getTimestamp("created_at"))
                    });
                }
            }
        }

        return messages;
    }
}
