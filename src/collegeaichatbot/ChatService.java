
package collegeaichatbot;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ChatService {

    private static final String API_URL =
            "https://generativelanguage.googleapis.com/v1beta/interactions";

    private static final String MODEL = "gemini-3.5-flash-lite";

    private static final int MAX_ATTEMPTS = 3;

    private static final ZoneId INDIA_ZONE =
            ZoneId.of("Asia/Kolkata");

    private static final HttpClient CLIENT =
            HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(20))
                    .build();

    // =========================================
    // NORMAL CHAT
    // =========================================

    public String getResponse(String message) {
        return getResponseInternal(message, false);
    }

    // =========================================
    // PDF CHAT
    // =========================================

    public String getPDFResponse(String message) {
        return getResponseInternal(message, true);
    }

    // =========================================
    // COMMON RESPONSE METHOD
    // =========================================

    private String getResponseInternal(
            String message,
            boolean pdfMode) {

        if (message == null || message.trim().isEmpty()) {
            return "Please enter a question.";
        }

        // Local answers for normal chat.
        if (!pdfMode) {

            String dateAnswer = getDateTimeResponse(message);

            if (dateAnswer != null) {
                return dateAnswer;
            }

            String localAnswer = getLocalResponse(message);

            if (localAnswer != null) {
                return localAnswer;
            }
        }

        
String apiKey = System.getenv("GEMINI_API_KEY");

// Support the alternative environment variable too.
if (apiKey == null || apiKey.trim().isEmpty()) {
    apiKey = System.getenv("GOOGLE_API_KEY");
}

if (apiKey == null || apiKey.trim().isEmpty()) {
    System.err.println("Gemini API key is missing.");

    return "Gemini API key is not configured. "
            + "Please restart the application after "
            + "configuring the API key.";
}

apiKey = apiKey.trim();

System.out.println("Gemini API key detected successfully.");
System.out.println("Gemini Model: " + MODEL);
System.out.println("Gemini Endpoint: " + API_URL);


        String systemInstruction =
                "You are CampusAI, an intelligent AI assistant "
                + "for college students.\n\n"

                + "GENERAL INSTRUCTIONS:\n"
                + "1. Answer questions clearly and accurately.\n"
                + "2. Support English, Hindi and Hinglish.\n"
                + "3. Explain technical concepts in simple language.\n"
                + "4. Give examples wherever useful.\n"
                + "5. Provide complete code when requested.\n"
                + "6. Help with assignments and exam preparation.\n"
                + "7. Answer general knowledge questions.\n"
                + "8. Help with career and interview preparation.\n"
                + "9. For current information, use Google Search "
                + "when available.\n"
                + "10. Distinguish sourced facts from general knowledge.\n\n"

                + "TECHNICAL SUBJECTS:\n"
                + "Java, Python, C, C++, HTML, CSS, JavaScript, "
                + "SQL, MySQL, DBMS, DSA, OOP, Operating Systems, "
                + "Computer Networks, Artificial Intelligence "
                + "and Machine Learning.\n\n"

                + "BCET COLLEGE INSTRUCTIONS:\n"
                + "You are the student assistant of Bengal College "
                + "of Engineering and Technology, Durgapur.\n"
                + "Use the supplied BCET knowledge base for "
                + "college-related questions.\n"
                + "Do not invent fees, admission dates, placement "
                + "statistics, faculty details or college policies.\n"
                + "If information is unavailable, direct students "
                + "to https://bcetdgp.ac.in/.\n\n"

                + "CONVERSATION STYLE:\n"
                + "Be polite, friendly, informative and helpful.\n"
                + "Use simple language and avoid unnecessary "
                + "generic suggestions.\n\n"

                + "OFFICIAL BCET KNOWLEDGE BASE:\n"
                + CollegeKnowledgeBase.getContext()

                + (pdfMode
                    ? "\n\nPDF ASSISTANT INSTRUCTIONS:\n"
                    + "The user is asking about an uploaded PDF.\n"
                    + "Read the supplied PDF text carefully.\n"
                    + "Base the answer primarily on the uploaded PDF.\n"
                    + "Do not give an unrelated general answer.\n"
                    + "If information is not present in the PDF, "
                    + "clearly say that it was not found.\n"
                    + "Do not invent facts, page numbers or quotations.\n"
                    + "Explain the answer in simple language.\n"
                    + "Support Hindi, English and Hinglish."
                    : "");

        // Google Search only for normal chat.
      String toolsJson = "";
        String requestBody =
                "{"
                + "\"model\":\"" + MODEL + "\","
                + "\"system_instruction\":\""
                + escapeJson(systemInstruction) + "\","
                + "\"input\":\""
                + escapeJson(message.trim()) + "\","
                + "\"store\":false"
                + toolsJson
                + "}";

        HttpRequest request;

        try {

            request = HttpRequest.newBuilder()
                    .uri(URI.create(API_URL))
                    .timeout(Duration.ofSeconds(90))
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(
                            requestBody,
                            StandardCharsets.UTF_8))
                    .build();

        } catch (Exception e) {

            System.err.println(
                    "Gemini request creation error: " + e.getMessage());

            return "Unable to create Gemini API request.";
        }

        // =====================================
        // RETRY HANDLING
        // =====================================

        for (int attempt = 1;
                attempt <= MAX_ATTEMPTS;
                attempt++) {

            try {

                System.out.println(
                        "CampusAI Gemini Attempt: " + attempt);

                System.out.println(
                        "Request Mode: "
                        + (pdfMode ? "PDF ASSISTANT" : "NORMAL CHAT"));

                HttpResponse<String> response = CLIENT.send(
                        request,
                        HttpResponse.BodyHandlers.ofString(
                                StandardCharsets.UTF_8));

                int status = response.statusCode();
                System.out.println("Gemini HTTP Status: " + status);

if (status < 200 || status >= 300) {
    System.err.println("Gemini Error Response: "
            + response.body());
}

                // Quota / rate-limit handling.
                if (status == 429) {

                    System.err.println(
                            "Gemini quota/rate limit: HTTP 429");

                    return "CampusAI is temporarily receiving "
                            + "too many AI requests. Please try again "
                            + "later. If this continues, check your "
                            + "Gemini API quota and billing settings.";
                }

                // Retry temporary server errors.
                if ((status == 503
                        || status == 500
                        || status == 502
                        || status == 504)
                        && attempt < MAX_ATTEMPTS) {

                    long delay =
                            1000L * (1L << (attempt - 1))
                            + ThreadLocalRandom.current()
                                    .nextLong(250, 751);

                    System.out.println(
                            "Gemini temporarily busy. Retrying...");

                    Thread.sleep(delay);
                    continue;
                }

                if (status < 200 || status >= 300) {

                    System.err.println(
                            "Gemini API HTTP Error: " + status);

                    return "Gemini API Error (HTTP "
                            + status + "):\n"
                            + extractErrorMessage(response.body());
                }

                String answer =
                        extractOutputText(response.body());

                if (answer == null || answer.trim().isEmpty()) {

                    return "Sorry, I could not generate an answer. "
                            + "Please try again.";
                }

                System.out.println(
                        "CampusAI response generated successfully.");

                return answer.trim();

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                return "Request interrupted. Please try again.";

            } catch (IOException e) {

                System.err.println(
                        "Gemini connection error: " + e.getMessage());

                return "Unable to connect to Gemini AI. "
                        + "Please check your internet connection.";

            } catch (Exception e) {

                System.err.println(
                        "Unexpected Gemini error: " + e.getMessage());

                return "Something went wrong while generating "
                        + "the response. Please try again.";
            }
        }

        return "Gemini is temporarily unavailable. "
                + "Please try again later.";
    }

    // =========================================
    // LOCAL FAQ RESPONSES
    // =========================================

    
private String getLocalResponse(String message) {

    String question = message.toLowerCase(Locale.ROOT)
            .replaceAll("[^\\p{L}\\p{N}\\s]", " ")
            .replaceAll("\\s+", " ")
            .trim();

    // =====================================
    // ADMISSIONS FAQ
    // =====================================

    if (question.contains("admission")
            || question.contains("admissions")
            || question.contains("admission process")
            || question.contains("how to apply")
            || question.contains("eligibility")
            || question.contains("admission criteria")
            || question.contains("admission procedure")) {

        return "CampusAI - BCET Admission Information\n\n"

                + "Welcome to Bengal College of Engineering "
                + "and Technology (BCET), Durgapur!\n\n"

                + "B.Tech Admission:\n"
                + "1. B.Tech is a 4-year undergraduate programme.\n"
                + "2. Admission is generally through WBJEE or "
                + "JEE Main counselling.\n"
                + "3. Eligible diploma candidates may apply through "
                + "JELET for lateral entry.\n"
                + "4. Applicants generally need Physics and "
                + "Mathematics in Class 12, along with an "
                + "approved third subject.\n\n"

                + "Other Courses:\n"
                + "BCET offers programmes in engineering and "
                + "other disciplines, including MBA, BBA and BCA.\n"
                + "Admission requirements differ by programme.\n\n"

                + "Important:\n"
                + "Eligibility, minimum marks, application dates, "
                + "fees and seat availability can change. "
                + "Please check the latest official admission "
                + "notification before applying.\n\n"

                + "Official Website: https://bcetdgp.ac.in/\n"
                + "Admission Helpline: 9547187777";
    }

    // =====================================
    // PLACEMENTS FAQ
    // =====================================

    if (question.contains("placement")
            || question.contains("placements")
            || question.contains("placement cell")
            || question.contains("campus recruitment")) {

        return "CampusAI - BCET Placement Information\n\n"

                + "The placement preparation process generally "
                + "includes:\n\n"

                + "1. Resume preparation\n"
                + "2. Aptitude assessment\n"
                + "3. Technical assessment\n"
                + "4. Coding or practical rounds\n"
                + "5. Technical interview\n"
                + "6. HR interview\n"
                + "7. Final selection\n\n"

                + "Students should prepare their technical "
                + "knowledge, communication skills, aptitude "
                + "and problem-solving skills.\n\n"

                + "For current placement statistics and visiting "
                + "companies, contact the BCET Placement Cell.\n\n"

                + "Official Website: https://bcetdgp.ac.in/";
    }

    return null;
}

    // =========================================
    // DATE AND TIME ANSWERS
    // =========================================

    private String getDateTimeResponse(String message) {

        String question = message.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}\\s]", " ")
                .replaceAll("\\s+", " ")
                .trim();

        boolean asksToday =
                question.contains("aaj")
                || question.contains("today");

        boolean asksDay =
                question.contains("day")
                || question.contains("din")
                || question.contains("weekday");

        boolean asksDate =
                question.contains("date")
                || question.contains("tarikh")
                || question.contains("tareekh");

        boolean asksTime =
                question.contains("time")
                || question.contains("samay")
                || question.contains("baje");

        if (!asksToday) {
            return null;
        }

        LocalDate today = LocalDate.now(INDIA_ZONE);

        if (asksTime) {

            LocalTime now = LocalTime.now(INDIA_ZONE);

            String time = now.format(
                    DateTimeFormatter.ofPattern(
                            "hh:mm a", Locale.ENGLISH));

            String date = today.format(
                    DateTimeFormatter.ofPattern(
                            "d MMMM yyyy", Locale.ENGLISH));

            return "Abhi India mein " + time
                    + " baj rahe hain.\nAaj " + date + " hai.";
        }

        if (asksDay || asksDate) {

            String day = today.format(
                    DateTimeFormatter.ofPattern(
                            "EEEE", Locale.ENGLISH));

            String date = today.format(
                    DateTimeFormatter.ofPattern(
                            "d MMMM yyyy", Locale.ENGLISH));

            if (asksDay && asksDate) {
                return "Aaj " + day + ", " + date + " hai.";
            }

            if (asksDay) {
                return "Aaj " + day + " hai.";
            }

            return "Aaj ki date " + date + " hai.";
        }

        return null;
    }

    // =========================================
    // EXTRACT GEMINI OUTPUT
    // =========================================

    private static String extractOutputText(String json) {

        if (json == null || json.isEmpty()) {
            return null;
        }

        Pattern pattern = Pattern.compile(
                "\"type\"\\s*:\\s*\"text\"\\s*,"
                + "\\s*\"text\"\\s*:\\s*"
                + "\"((?:\\\\.|[^\"\\\\])*)\"",
                Pattern.DOTALL);

        Matcher matcher = pattern.matcher(json);

        StringBuilder result = new StringBuilder();

        while (matcher.find()) {

            String text = unescapeJson(matcher.group(1));

            if (!text.isEmpty()) {

                if (result.length() > 0) {
                    result.append("\n");
                }

                result.append(text);
            }
        }

        if (result.length() > 0) {
            return result.toString();
        }

        Pattern fallback = Pattern.compile(
                "\"output_text\"\\s*:\\s*"
                + "\"((?:\\\\.|[^\"\\\\])*)\"",
                Pattern.DOTALL);

        Matcher fallbackMatcher = fallback.matcher(json);

        if (fallbackMatcher.find()) {
            return unescapeJson(fallbackMatcher.group(1));
        }

        Pattern textPattern = Pattern.compile(
                "\"text\"\\s*:\\s*"
                + "\"((?:\\\\.|[^\"\\\\])*)\"",
                Pattern.DOTALL);

        Matcher textMatcher = textPattern.matcher(json);

        String lastText = null;

        while (textMatcher.find()) {
            lastText = unescapeJson(textMatcher.group(1));
        }

        return lastText;
    }

    // =========================================
    // EXTRACT API ERROR
    // =========================================

    private static String extractErrorMessage(String json) {

        if (json == null || json.isEmpty()) {
            return "Unknown Gemini API error.";
        }

        Pattern pattern = Pattern.compile(
                "\"message\"\\s*:\\s*"
                + "\"((?:\\\\.|[^\"\\\\])*)\"",
                Pattern.DOTALL);

        Matcher matcher = pattern.matcher(json);

        if (matcher.find()) {
            return unescapeJson(matcher.group(1));
        }

        return "Please check Gemini API configuration.";
    }

    // =========================================
    // JSON ESCAPE
    // =========================================

    private static String escapeJson(String value) {

        StringBuilder result = new StringBuilder();

        for (int i = 0; i < value.length(); i++) {

            char c = value.charAt(i);

            switch (c) {

                case '"':
                    result.append("\\\"");
                    break;

                case '\\':
                    result.append("\\\\");
                    break;

                case '\n':
                    result.append("\\n");
                    break;

                case '\r':
                    result.append("\\r");
                    break;

                case '\t':
                    result.append("\\t");
                    break;

                case '\b':
                    result.append("\\b");
                    break;

                case '\f':
                    result.append("\\f");
                    break;

                default:

                    if (c < 0x20) {

                        result.append(String.format(
                                "\\u%04x", (int) c));

                    } else {

                        result.append(c);
                    }
            }
        }

        return result.toString();
    }

    // =========================================
    // JSON UNESCAPE
    // =========================================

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
}
