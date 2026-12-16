
package collegeaichatbot;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;

public class ChatHistoryDAO {

    public long getOrCreateSession(long userId) throws Exception {

        String sql = """
            INSERT INTO chat_sessions (user_id, title)
            VALUES (?, 'New Chat')
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     sql, PreparedStatement.RETURN_GENERATED_KEYS)) {

            ps.setLong(1, userId);
            ps.executeUpdate();

            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    return rs.getLong(1);
                }
            }
        }

        throw new Exception("Could not create chat session");
    }

    public void saveMessage(
            long sessionId, String sender, String message)
            throws Exception {

        if (!"USER".equals(sender) && !"ASSISTANT".equals(sender)) {
            throw new IllegalArgumentException("Invalid sender");
        }

        String sql = """
            INSERT INTO chat_messages (session_id, sender, message)
            VALUES (?, ?, ?)
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setLong(1, sessionId);
            ps.setString(2, sender);
            ps.setString(3, message);
            ps.executeUpdate();
        }
    }

    public void updateSessionTitle(long sessionId, String title)
            throws Exception {

        String sql = """
            UPDATE chat_sessions
            SET title = ?, updated_at = CURRENT_TIMESTAMP
            WHERE id = ?
            """;

        try (Connection con = DatabaseConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setString(1, title);
            ps.setLong(2, sessionId);
            ps.executeUpdate();
        }
    }
}
