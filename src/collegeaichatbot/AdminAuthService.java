
package collegeaichatbot;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

public class AdminAuthService {

    private static final ConcurrentHashMap<String, String> sessions =
            new ConcurrentHashMap<>();

    private static final SecureRandom random = new SecureRandom();

    private final AdminDAO adminDAO = new AdminDAO();

    public String login(String email, String password) throws Exception {

        if (email == null || password == null
                || email.trim().isEmpty() || password.isEmpty()) {
            return null;
        }

        if (!adminDAO.loginAdmin(email, password)) {
            return null;
        }

        byte[] tokenBytes = new byte[32];
        random.nextBytes(tokenBytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(tokenBytes);

        sessions.put(token, email.trim().toLowerCase());

        return token;
    }

    public boolean isAdmin(String token) {

        if (token == null || token.isBlank()) {
            return false;
        }

        return sessions.containsKey(token);
    }

    public String getAdminEmail(String token) {
        return sessions.get(token);
    }

    public void logout(String token) {

        if (token != null) {
            sessions.remove(token);
        }
    }
}
