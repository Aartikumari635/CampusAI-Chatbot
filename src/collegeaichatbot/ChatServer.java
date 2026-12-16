
package collegeaichatbot;

import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpExchange;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatServer {

    private static final ChatService chatService =
            new ChatService();

    private static final StudentAuthService studentAuth =
            new StudentAuthService();

    private static final AdminAuthService adminAuth =
            new AdminAuthService();

    private static final StudentDAO studentDAO =
            new StudentDAO();

    private static final UserDAO userDAO =
            new UserDAO();

    private static final AdminDashboardDAO dashboardDAO =
            new AdminDashboardDAO();

    private static final ChatHistoryDAO historyDAO =
            new ChatHistoryDAO();

    private static final PDFService pdfService =
            new PDFService();

    private static final ConcurrentHashMap<String, Long>
            activeSessions = new ConcurrentHashMap<>();

    // One PDF context per student
    private static final Map<Long, String> studentPDFs =
            new ConcurrentHashMap<>();

    private static final int MAX_PDF_SIZE =
            5 * 1024 * 1024;

    private static final int MAX_PDF_TEXT =
            100000;

    private static final Path STATIC_FOLDER = Paths.get(
        "C:\\Users\\kriaa\\OneDrive\\Documents\\NetBeansProjects\\CollegeAIChatbot\\src\\static"
    ).toAbsolutePath().normalize();


    // =====================================================
    // START SERVER
    // =====================================================

    public static void startServer() throws IOException {

        System.out.println("Starting CampusAI Server...");

        System.out.println("Static folder: " + STATIC_FOLDER);

        System.out.println("Index exists: "
                + Files.exists(STATIC_FOLDER.resolve("index.html")));

        if (!Files.exists(STATIC_FOLDER.resolve("index.html"))) {
            throw new IOException(
                    "index.html not found inside static folder: "
                    + STATIC_FOLDER);
        }

        HttpServer server = HttpServer.create(
                new InetSocketAddress(8082), 0);

        server.createContext("/", ChatServer::handleRequest);

        server.setExecutor(null);

        server.start();

        System.out.println("================================");
        System.out.println("CampusAI Server Started!");
        System.out.println("Website: http://localhost:8082");
        System.out.println("Chat API: /api/chat");
        System.out.println("Student API: /api/student/");
        System.out.println("Admin API: /api/admin/");
        System.out.println("PDF Upload API: /api/pdf/upload");
        System.out.println("PDF Ask API: /api/pdf/ask");
        System.out.println("PDF Remove API: /api/pdf/remove");
        System.out.println("================================");
    }


    // =====================================================
    // MAIN REQUEST HANDLER
    // =====================================================

    private static void handleRequest(HttpExchange exchange)
            throws IOException {

        String path = exchange.getRequestURI().getPath();
        String method = exchange.getRequestMethod();

        try {

            // Ignore Chrome DevTools automatic request
            if (path.equals(
                    "/.well-known/appspecific/com.chrome.devtools.json")) {

                sendNoContent(exchange);
                return;
            }

            // Favicon is optional
            if (path.equals("/favicon.ico")
                    && !Files.exists(STATIC_FOLDER.resolve("favicon.ico"))) {

                sendNoContent(exchange);
                return;
            }


            // =================================================
            // STUDENT REGISTER
            // =================================================

            if (path.equals("/api/student/register")
                    && method.equalsIgnoreCase("POST")) {

                String body = readBody(exchange);

                String name = getJsonValue(body, "name");
                String email = getJsonValue(body, "email");
                String password = getJsonValue(body, "password");

                String token =
                        studentAuth.register(name, email, password);

                if (token == null) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Registration failed. Check details or email already exists.\"}");

                } else {

                    sendResponse(exchange, 200,
                            "{\"success\":true,\"token\":\""
                            + escapeJson(token) + "\"}");
                }

                return;
            }


            // =================================================
            // STUDENT LOGIN
            // =================================================

            if (path.equals("/api/student/login")
                    && method.equalsIgnoreCase("POST")) {

                String body = readBody(exchange);

                String email = getJsonValue(body, "email");
                String password = getJsonValue(body, "password");

                String token = studentAuth.login(email, password);

                if (token == null) {

                    sendResponse(exchange, 401,
                            "{\"error\":\"Invalid login or account blocked\"}");

                } else {

                    sendResponse(exchange, 200,
                            "{\"success\":true,\"token\":\""
                            + escapeJson(token) + "\"}");
                }

                return;
            }


            // =================================================
            // STUDENT LOGOUT
            // =================================================

            if (path.equals("/api/student/logout")
                    && method.equalsIgnoreCase("POST")) {

                String token = getToken(exchange);

                // Get ID before invalidating token
                Long userId = getStudentId(token);

                if (token != null && !token.isEmpty()) {

                    activeSessions.remove(token);

                    studentAuth.logout(token);
                }

                if (userId != null) {
                    studentPDFs.remove(userId);
                }

                sendResponse(exchange, 200,
                        "{\"success\":true,\"message\":\"Logged out\"}");

                return;
            }


            // =================================================
            // ADMIN LOGIN
            // =================================================

            if (path.equals("/api/admin/login")
                    && method.equalsIgnoreCase("POST")) {

                String body = readBody(exchange);

                String email = getJsonValue(body, "email");
                String password = getJsonValue(body, "password");

                String token = adminAuth.login(email, password);

                if (token == null) {

                    sendResponse(exchange, 401,
                            "{\"error\":\"Invalid admin login\"}");

                } else {

                    sendResponse(exchange, 200,
                            "{\"success\":true,\"token\":\""
                            + escapeJson(token) + "\"}");
                }

                return;
            }


            // =================================================
            // ADMIN LOGOUT
            // =================================================

            if (path.equals("/api/admin/logout")
                    && method.equalsIgnoreCase("POST")) {

                String token = getToken(exchange);

                if (token != null) {
                    adminAuth.logout(token);
                }

                sendResponse(exchange, 200,
                        "{\"success\":true,\"message\":\"Admin logged out\"}");

                return;
            }


            // =================================================
            // ADMIN STATISTICS
            // =================================================

            if (path.equals("/api/admin/stats")
                    && method.equalsIgnoreCase("GET")) {

                if (!isAdmin(exchange)) {
                    sendUnauthorized(exchange);
                    return;
                }

                int total = dashboardDAO.getStudentCount(null);
                int active = dashboardDAO.getStudentCount("ACTIVE");
                int blocked = dashboardDAO.getStudentCount("BLOCKED");

                String json = "{"
                        + "\"totalStudents\":" + total + ","
                        + "\"activeStudents\":" + active + ","
                        + "\"blockedStudents\":" + blocked
                        + "}";

                sendResponse(exchange, 200, json);

                return;
            }


            // =================================================
            // ADMIN STUDENT LIST
            // =================================================

            if (path.equals("/api/admin/students")
                    && method.equalsIgnoreCase("GET")) {

                if (!isAdmin(exchange)) {
                    sendUnauthorized(exchange);
                    return;
                }

                List<String[]> students =
                        userDAO.getAllStudents();

                StringBuilder json = new StringBuilder("[");

                boolean first = true;

                for (String[] student : students) {

                    if (!first) {
                        json.append(",");
                    }

                    first = false;

                    json.append("{")
                        .append("\"id\":").append(student[0]).append(",")
                        .append("\"name\":\"").append(escapeJson(student[1])).append("\",")
                        .append("\"email\":\"").append(escapeJson(student[2])).append("\",")
                        .append("\"status\":\"").append(escapeJson(student[3])).append("\",")
                        .append("\"createdAt\":\"").append(escapeJson(student[4])).append("\",")
                        .append("\"lastLogin\":\"").append(escapeJson(student[5])).append("\"")
                        .append("}");
                }

                json.append("]");

                sendResponse(exchange, 200, json.toString());

                return;
            }


            // =================================================
            // ADMIN BLOCK / UNBLOCK STUDENT
            // =================================================

            if (path.equals("/api/admin/student/status")
                    && method.equalsIgnoreCase("POST")) {

                if (!isAdmin(exchange)) {
                    sendUnauthorized(exchange);
                    return;
                }

                String body = readBody(exchange);

                String userIdText =
                        getJsonValue(body, "userId");

                String status =
                        getJsonValue(body, "status");

                if (userIdText == null || status == null) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Missing student ID or status\"}");

                    return;
                }

                long userId = Long.parseLong(userIdText);

                if (!"ACTIVE".equals(status)
                        && !"BLOCKED".equals(status)) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Invalid status\"}");

                    return;
                }

                boolean updated =
                        userDAO.updateStudentStatus(userId, status);

                sendResponse(exchange, updated ? 200 : 404,
                        "{\"success\":" + updated + "}");

                return;
            }


            // =================================================
            // ADMIN STUDENT CHAT LIST
            // =================================================

            if (path.equals("/api/admin/student/chats")
                    && method.equalsIgnoreCase("POST")) {

                if (!isAdmin(exchange)) {
                    sendUnauthorized(exchange);
                    return;
                }

                String body = readBody(exchange);

                String userIdText =
                        getJsonValue(body, "userId");

                if (userIdText == null) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Student ID required\"}");

                    return;
                }

                long userId = Long.parseLong(userIdText);

                List<String[]> chats =
                        dashboardDAO.getStudentChats(userId);

                StringBuilder json = new StringBuilder("[");

                boolean first = true;

                for (String[] chat : chats) {

                    if (!first) {
                        json.append(",");
                    }

                    first = false;

                    json.append("{")
                        .append("\"id\":").append(chat[0]).append(",")
                        .append("\"title\":\"").append(escapeJson(chat[1])).append("\",")
                        .append("\"createdAt\":\"").append(escapeJson(chat[2])).append("\",")
                        .append("\"updatedAt\":\"").append(escapeJson(chat[3])).append("\"")
                        .append("}");
                }

                json.append("]");

                sendResponse(exchange, 200, json.toString());

                return;
            }


            // =================================================
            // ADMIN CHAT MESSAGES
            // =================================================

            if (path.equals("/api/admin/chat/messages")
                    && method.equalsIgnoreCase("POST")) {

                if (!isAdmin(exchange)) {
                    sendUnauthorized(exchange);
                    return;
                }

                String body = readBody(exchange);

                String sessionText =
                        getJsonValue(body, "sessionId");

                if (sessionText == null) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Session ID required\"}");

                    return;
                }

                long sessionId = Long.parseLong(sessionText);

                List<String[]> messages =
                        dashboardDAO.getChatMessages(sessionId);

                StringBuilder json = new StringBuilder("[");

                boolean first = true;

                for (String[] message : messages) {

                    if (!first) {
                        json.append(",");
                    }

                    first = false;

                    json.append("{")
                        .append("\"sender\":\"").append(escapeJson(message[0])).append("\",")
                        .append("\"message\":\"").append(escapeJson(message[1])).append("\",")
                        .append("\"createdAt\":\"").append(escapeJson(message[2])).append("\"")
                        .append("}");
                }

                json.append("]");

                sendResponse(exchange, 200, json.toString());

                return;
            }


            // =================================================
            // PDF UPLOAD API
            // =================================================

            if (path.equals("/api/pdf/upload")
                    && method.equalsIgnoreCase("POST")) {

                Long userId = getStudentId(getToken(exchange));

                if (userId == null) {

                    sendResponse(exchange, 401,
                            "{\"error\":\"Student login required\"}");

                    return;
                }

                String contentType = exchange.getRequestHeaders()
                        .getFirst("Content-Type");

                if (contentType == null
                        || !contentType.toLowerCase()
                                .contains("application/pdf")) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Please upload a PDF file\"}");

                    return;
                }

                byte[] pdfBytes = exchange.getRequestBody()
                        .readNBytes(MAX_PDF_SIZE + 1);

                if (pdfBytes.length > MAX_PDF_SIZE) {

                    sendResponse(exchange, 413,
                            "{\"error\":\"Maximum PDF size is 5 MB\"}");

                    return;
                }

                // Check PDF signature
                if (pdfBytes.length < 5
                        || pdfBytes[0] != '%'
                        || pdfBytes[1] != 'P'
                        || pdfBytes[2] != 'D'
                        || pdfBytes[3] != 'F'
                        || pdfBytes[4] != '-') {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Invalid PDF file\"}");

                    return;
                }

                Path tempPDF = null;

                try {

                    tempPDF = Files.createTempFile(
                            "campusai-", ".pdf");

                    Files.write(tempPDF, pdfBytes);

                    String extractedText =
                            pdfService.extractText(tempPDF.toFile());

                    if (extractedText == null
                            || extractedText.trim().isEmpty()
                            || isPDFError(extractedText)) {

                        sendResponse(exchange, 400,
                                "{\"error\":\""
                                + escapeJson(
                                        extractedText == null
                                        ? "Unable to extract PDF text."
                                        : extractedText)
                                + "\"}");

                        return;
                    }

                    if (extractedText.length() > MAX_PDF_TEXT) {

                        extractedText =
                                extractedText.substring(0, MAX_PDF_TEXT);
                    }

                    studentPDFs.put(userId, extractedText);

                    sendResponse(exchange, 200,
                            "{\"success\":true,"
                            + "\"message\":\"PDF uploaded successfully\","
                            + "\"characters\":"
                            + extractedText.length()
                            + "}");

                } finally {

                    if (tempPDF != null) {
                        Files.deleteIfExists(tempPDF);
                    }
                }

                return;
            }


            // =================================================
            // PDF QUESTION API
            // =================================================

            if (path.equals("/api/pdf/ask")
                    && method.equalsIgnoreCase("POST")) {

                Long userId = getStudentId(getToken(exchange));

                if (userId == null) {

                    sendResponse(exchange, 401,
                            "{\"error\":\"Student login required\"}");

                    return;
                }

                String pdfText = studentPDFs.get(userId);

                if (pdfText == null || pdfText.trim().isEmpty()) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Please upload a PDF first\"}");

                    return;
                }

                String body = readBody(exchange);

                String question =
                        getJsonValue(body, "question");

                if (question == null || question.trim().isEmpty()) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Please enter a question\"}");

                    return;
                }

                String prompt =
                        "You are CampusAI PDF Assistant.\n\n"
                        + "Answer the student's question using "
                        + "the uploaded PDF content below.\n\n"
                        + "INSTRUCTIONS:\n"
                        + "1. Use the PDF as your primary source.\n"
                        + "2. Do not invent information missing from it.\n"
                        + "3. If the answer is not present, clearly "
                        + "say it is not found in the uploaded PDF.\n"
                        + "4. Explain in simple language.\n"
                        + "5. Use examples when helpful.\n"
                        + "6. Support Hindi, English and Hinglish.\n\n"
                        + "UPLOADED PDF CONTENT:\n"
                        + pdfText
                        + "\n\nSTUDENT QUESTION:\n"
                        + question.trim();

                String answer =
                        chatService.getPDFResponse(prompt);

                sendResponse(exchange, 200,
                        "{\"response\":\""
                        + escapeJson(answer) + "\"}");

                return;
            }


            // =================================================
            // REMOVE PDF CONTEXT
            // =================================================

            if (path.equals("/api/pdf/remove")
                    && method.equalsIgnoreCase("POST")) {

                Long userId = getStudentId(getToken(exchange));

                if (userId == null) {

                    sendResponse(exchange, 401,
                            "{\"error\":\"Student login required\"}");

                    return;
                }

                studentPDFs.remove(userId);

                sendResponse(exchange, 200,
                        "{\"success\":true,"
                        + "\"message\":\"PDF context removed\"}");

                return;
            }


            // =================================================
            // NORMAL CHAT API
            // =================================================

            if (path.equals("/api/chat")) {

                if (!method.equalsIgnoreCase("POST")) {

                    sendResponse(exchange, 405,
                            "{\"error\":\"POST method required\"}");

                    return;
                }

                String body = readBody(exchange);

                String message =
                        getJsonValue(body, "message");

                if (message == null || message.isBlank()) {

                    sendResponse(exchange, 400,
                            "{\"error\":\"Message is required\"}");

                    return;
                }

                String studentToken = getToken(exchange);

                Long userId = null;

                long sessionId = -1;

                if (studentToken != null) {

                    userId = studentAuth.getStudentId(studentToken);

                    if (userId == null) {

                        sendResponse(exchange, 401,
                                "{\"error\":\"Student login required\"}");

                        return;
                    }

                    sessionId = activeSessions.getOrDefault(
                            studentToken, -1L);

                    if (sessionId == -1) {

                        sessionId =
                                historyDAO.getOrCreateSession(userId);

                        activeSessions.put(studentToken, sessionId);

                        historyDAO.updateSessionTitle(
                                sessionId, makeTitle(message));
                    }

                    historyDAO.saveMessage(
                            sessionId, "USER", message);
                }

                String answer = chatService.getResponse(message);

                if (userId != null) {

                    historyDAO.saveMessage(
                            sessionId, "ASSISTANT", answer);
                }

                String json =
                        "{\"response\":\""
                        + escapeJson(answer) + "\"}";

                sendResponse(exchange, 200, json);

                return;
            }


            // =================================================
            // STATIC WEBSITE FILES
            // =================================================

            serveStaticFile(exchange, path);

        } catch (Exception e) {

            e.printStackTrace();

            sendResponse(exchange, 500,
                    "{\"error\":\"Internal server error\"}");
        }
    }


    // =====================================================
    // GET STUDENT ID FROM TOKEN
    // =====================================================

    private static Long getStudentId(String token) {

        if (token == null || token.trim().isEmpty()) {
            return null;
        }

        return studentAuth.getStudentId(token);
    }


    // =====================================================
    // PDF ERROR CHECK
    // =====================================================

    private static boolean isPDFError(String text) {

        if (text == null) {
            return true;
        }

        text = text.trim();

        return text.startsWith("Unable to read")
                || text.startsWith("No readable")
                || text.startsWith("PDF file not")
                || text.startsWith("Please upload")
                || text.startsWith("Password-protected")
                || text.startsWith("The PDF is")
                || text.startsWith("PDF is too");
    }


    // =====================================================
    // READ REQUEST BODY
    // =====================================================

    private static String readBody(HttpExchange exchange)
            throws IOException {

        return new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8);
    }


    // =====================================================
    // JSON VALUE EXTRACTOR
    // Supports both quoted strings and numeric IDs
    // =====================================================

    private static String getJsonValue(String json, String key) {

        if (json == null || key == null) {
            return null;
        }

        // First: quoted JSON string
        Pattern stringPattern = Pattern.compile(
                "\"" + Pattern.quote(key)
                + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

        Matcher stringMatcher = stringPattern.matcher(json);

        if (stringMatcher.find()) {
            return unescapeJson(stringMatcher.group(1));
        }

        // Second: numeric or boolean JSON value
        Pattern valuePattern = Pattern.compile(
                "\"" + Pattern.quote(key)
                + "\"\\s*:\\s*(-?\\d+(?:\\.\\d+)?|true|false)");

        Matcher valueMatcher = valuePattern.matcher(json);

        if (valueMatcher.find()) {
            return valueMatcher.group(1);
        }

        return null;
    }


    // =====================================================
    // GET BEARER TOKEN
    // =====================================================

    private static String getToken(HttpExchange exchange) {

        String header = exchange.getRequestHeaders()
                .getFirst("Authorization");

        if (header == null
                || !header.startsWith("Bearer ")) {

            return null;
        }

        return header.substring(7).trim();
    }


    // =====================================================
    // ADMIN AUTHENTICATION
    // =====================================================

    private static boolean isAdmin(HttpExchange exchange) {

        String token = getToken(exchange);

        return adminAuth.isAdmin(token);
    }


    private static void sendUnauthorized(HttpExchange exchange)
            throws IOException {

        sendResponse(exchange, 401,
                "{\"error\":\"Admin login required\"}");
    }


    // =====================================================
    // CHAT TITLE
    // =====================================================

    private static String makeTitle(String message) {

        String title = message.trim();

        if (title.length() > 60) {
            title = title.substring(0, 60);
        }

        return title;
    }


    // =====================================================
    // STATIC FILE SERVER
    // =====================================================

    private static void serveStaticFile(
            HttpExchange exchange,
            String path) throws IOException {

        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {

            sendResponse(exchange, 405,
                    "{\"error\":\"Method not allowed\"}");

            return;
        }

        if (path.equals("/")) {
            path = "/index.html";
        }

        Path file = STATIC_FOLDER.resolve(
                path.substring(1)).normalize();

        // Prevent access outside static folder
        if (!file.startsWith(STATIC_FOLDER)) {

            sendResponse(exchange, 403,
                    "{\"error\":\"Access denied\"}");

            return;
        }

        if (!Files.exists(file) || Files.isDirectory(file)) {

            // Missing optional browser files are normal
            if (path.equals("/favicon.ico")
                    || path.startsWith("/.well-known/")) {

                sendNoContent(exchange);
                return;
            }

            System.out.println("Static file not found: " + file);

            sendResponse(exchange, 404,
                    "{\"error\":\"File not found\"}");

            return;
        }

        String name = file.getFileName()
                .toString().toLowerCase();

        String type = "application/octet-stream";

        if (name.endsWith(".html")) {

            type = "text/html; charset=UTF-8";

        } else if (name.endsWith(".css")) {

            type = "text/css; charset=UTF-8";

        } else if (name.endsWith(".js")) {

            type = "application/javascript; charset=UTF-8";

        } else if (name.endsWith(".json")
                || name.endsWith(".webmanifest")) {

            type = "application/json; charset=UTF-8";

        } else if (name.endsWith(".png")) {

            type = "image/png";

        } else if (name.endsWith(".jpg")
                || name.endsWith(".jpeg")) {

            type = "image/jpeg";

        } else if (name.endsWith(".gif")) {

            type = "image/gif";

        } else if (name.endsWith(".webp")) {

            type = "image/webp";

        } else if (name.endsWith(".svg")) {

            type = "image/svg+xml";

        } else if (name.endsWith(".ico")) {

            type = "image/x-icon";

        } else if (name.endsWith(".woff")) {

            type = "font/woff";

        } else if (name.endsWith(".woff2")) {

            type = "font/woff2";
        }

        byte[] data = Files.readAllBytes(file);

        exchange.getResponseHeaders().set(
                "Content-Type", type);

        exchange.getResponseHeaders().set(
                "X-Content-Type-Options", "nosniff");

        exchange.sendResponseHeaders(200, data.length);

        try (OutputStream output = exchange.getResponseBody()) {
            output.write(data);
        }
    }


    // =====================================================
    // EMPTY RESPONSE
    // Used for optional browser requests
    // =====================================================

    private static void sendNoContent(HttpExchange exchange)
            throws IOException {

        exchange.sendResponseHeaders(204, -1);
        exchange.close();
    }


    // =====================================================
    // JSON UNESCAPE
    // =====================================================

    private static String unescapeJson(String value) {

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < value.length(); i++) {

            char c = value.charAt(i);

            if (c == '\\' && i + 1 < value.length()) {

                char next = value.charAt(++i);

                switch (next) {

                    case 'n':
                        result.append('\n');
                        break;

                    case 'r':
                        result.append('\r');
                        break;

                    case 't':
                        result.append('\t');
                        break;

                    case 'b':
                        result.append('\b');
                        break;

                    case 'f':
                        result.append('\f');
                        break;

                    case '"':
                        result.append('"');
                        break;

                    case '\\':
                        result.append('\\');
                        break;

                    case '/':
                        result.append('/');
                        break;

                    case 'u':

                        if (i + 4 < value.length()) {

                            try {

                                result.append((char) Integer.parseInt(
                                        value.substring(i + 1, i + 5), 16));

                                i += 4;

                            } catch (NumberFormatException e) {

                                result.append('u');
                            }
                        }

                        break;

                    default:
                        result.append(next);
                }

            } else {

                result.append(c);
            }
        }

        return result.toString();
    }


    // =====================================================
    // JSON ESCAPE
    // =====================================================

    private static String escapeJson(String value) {

        if (value == null) {
            return "";
        }

        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t")
                .replace("\b", "\\b")
                .replace("\f", "\\f");
    }


    // =====================================================
    // SEND JSON RESPONSE
    // =====================================================

    private static void sendResponse(
            HttpExchange exchange,
            int status,
            String response) throws IOException {

        byte[] data = response.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=UTF-8");

        exchange.getResponseHeaders().set(
                "X-Content-Type-Options", "nosniff");

        exchange.sendResponseHeaders(status, data.length);

        try (OutputStream output = exchange.getResponseBody()) {
            output.write(data);
        }
    }


    // =====================================================
    // MAIN METHOD
    // =====================================================

    public static void main(String[] args) {

        System.out.println("Starting CampusAI...");

        try {

            startServer();

        } catch (IOException e) {

            System.err.println("CampusAI Server Error!");
            e.printStackTrace();
        }
    }
}
