
package collegeaichatbot;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;

public class StudentAuthService {

    private static final ConcurrentHashMap<String, Long> sessions =
            new ConcurrentHashMap<>();

    private static final SecureRandom random = new SecureRandom();

    private final StudentDAO studentDAO = new StudentDAO();

    public String register(String name, String email, String password)
            throws Exception {

        if (password == null || password.length() < 8) {
            return null;
        }

        boolean registered =
                studentDAO.registerStudent(name, email, password);

        if (!registered) {
            return null;
        }

        return login(email, password);
    }

    public String login(String email, String password) throws Exception {

        long userId = studentDAO.loginStudent(email, password);

        if (userId == -1) {
            return null;
        }

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);

        sessions.put(token, userId);

        return token;
    }

    public boolean isStudent(String token) {
        return token != null && sessions.containsKey(token);
    }

    public Long getStudentId(String token) {
        return sessions.get(token);
    }

    public void logout(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }
}
