
package collegeaichatbot;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.text.PDFTextStripper;

public class PDFService {

    private static final int MAX_PDF_PAGES = 20;
    private static final int MAX_TEXT_LENGTH = 100000;

    // Correct Gemini OCR API URL
    private static final String OCR_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/"
            + "gemini-3.5-flash-lite:generateContent";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();

    public String extractText(File pdfFile) {

        if (pdfFile == null || !pdfFile.exists()
                || !pdfFile.isFile()) {
            return "PDF file not found.";
        }

        if (!pdfFile.getName().toLowerCase().endsWith(".pdf")) {
            return "Please upload a valid PDF file.";
        }

        try (PDDocument document = PDDocument.load(pdfFile)) {

            if (document.isEncrypted()) {
                return "Password-protected PDFs are not supported.";
            }

            int pages = document.getNumberOfPages();

            if (pages == 0) {
                return "The PDF is empty.";
            }

            if (pages > MAX_PDF_PAGES) {
                return "PDF is too large. Maximum supported pages: "
                        + MAX_PDF_PAGES;
            }

            // Step 1: Try normal PDF text extraction
            PDFTextStripper stripper = new PDFTextStripper();

            String extractedText = stripper.getText(document);

            if (extractedText != null
                    && !extractedText.trim().isEmpty()) {

                return limitText(extractedText.trim());
            }

            // Step 2: Use Gemini OCR for scanned PDFs
            String apiKey = System.getenv("GEMINI_API_KEY");

            if (apiKey == null || apiKey.trim().isEmpty()) {
                return "OCR failed: GEMINI_API_KEY is not configured.";
            }

            PDFRenderer renderer = new PDFRenderer(document);

            StringBuilder result = new StringBuilder();

            for (int page = 0; page < pages; page++) {

                BufferedImage image = renderer.renderImageWithDPI(
                        page, 180, ImageType.RGB);

                ByteArrayOutputStream output =
                        new ByteArrayOutputStream();

                ImageIO.write(image, "png", output);

                String base64 = Base64.getEncoder()
                        .encodeToString(output.toByteArray());

                String pageText = performOCR(base64);

                if (pageText == null || pageText.trim().isEmpty()) {
                    continue;
                }

                result.append("\nPage ")
                        .append(page + 1)
                        .append(":\n")
                        .append(pageText)
                        .append("\n");

                if (result.length() >= MAX_TEXT_LENGTH) {
                    break;
                }
            }

            if (result.toString().trim().isEmpty()) {
                return "OCR could not read text from this PDF.";
            }

            return limitText(result.toString().trim());

        } catch (Exception e) {

            System.err.println("PDF processing error: "
                    + e.getMessage());

            return "Unable to process PDF: " + e.getMessage();
        }
    }

    private String performOCR(String base64) throws Exception {

        String apiKey = System.getenv("GEMINI_API_KEY");

        String prompt =
                "Read this certificate or document image carefully. "
                + "Extract all visible text accurately. "
                + "Preserve names, dates, organization names, "
                + "certificate details and other information. "
                + "Do not invent missing text. "
                + "Return only the extracted text.";

        String requestBody =
                "{"
                + "\"contents\":[{"
                + "\"parts\":["
                + "{\"text\":\"" + escapeJSON(prompt) + "\"},"
                + "{"
                + "\"inline_data\":{"
                + "\"mime_type\":\"image/png\","
                + "\"data\":\"" + base64 + "\""
                + "}"
                + "}"
                + "]"
                + "}]"
                + "}";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(OCR_URL))
                .timeout(Duration.ofSeconds(90))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", apiKey)
                .POST(HttpRequest.BodyPublishers.ofString(
                        requestBody, StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response = httpClient.send(
                request,
                HttpResponse.BodyHandlers.ofString(
                        StandardCharsets.UTF_8));

        if (response.statusCode() != 200) {

            System.err.println("Gemini OCR error: "
                    + response.body());

            throw new Exception(
                    "Gemini OCR request failed. HTTP "
                    + response.statusCode());
        }

        return extractResponseText(response.body());
    }

    private String extractResponseText(String json) {

        Pattern pattern = Pattern.compile(
                "\"text\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");

        Matcher matcher = pattern.matcher(json);

        StringBuilder text = new StringBuilder();

        while (matcher.find()) {

            if (text.length() > 0) {
                text.append("\n");
            }

            text.append(unescapeJSON(matcher.group(1)));
        }

        return text.toString().trim();
    }

    private String escapeJSON(String value) {

        return value.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }

    private String unescapeJSON(String value) {

        return value.replace("\\n", "\n")
                .replace("\\r", "\r")
                .replace("\\t", "\t")
                .replace("\\\"", "\"")
                .replace("\\\\", "\\");
    }

    private String limitText(String text) {

        if (text.length() > MAX_TEXT_LENGTH) {
            return text.substring(0, MAX_TEXT_LENGTH);
        }

        return text;
    }
}
