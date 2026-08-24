package com.example.documentsummaryassistant;

import org.apache.tika.Tika;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api")
@CrossOrigin
public class DocumentController {

    private final Tika tika = new Tika();

    private static final String TESSERACT_PATH =
            "C:\\Program Files\\Tesseract-OCR\\tesseract.exe";

    private static final String TESSDATA_PATH =
            "C:\\Program Files\\Tesseract-OCR\\tessdata";

    @PostMapping("/summarize")
    public ResponseEntity<?> summarize(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "length", defaultValue = "medium") String length) {

        try {

            if (file == null || file.isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "error",
                                "Please upload a document."
                        ));
            }

            String fileName = file.getOriginalFilename();

            if (fileName == null || fileName.trim().isEmpty()) {
                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "error",
                                "Invalid file."
                        ));
            }

            String lowerName = fileName.toLowerCase();

            boolean isImage =
                    lowerName.endsWith(".jpg")
                    || lowerName.endsWith(".jpeg")
                    || lowerName.endsWith(".png");

            boolean isDocument =
                    lowerName.endsWith(".pdf")
                    || lowerName.endsWith(".ppt")
                    || lowerName.endsWith(".pptx")
                    || lowerName.endsWith(".txt");

            if (!isImage && !isDocument) {
                return ResponseEntity.badRequest()
                        .body(Map.of(
                                "error",
                                "Unsupported file type."
                        ));
            }

            String text;

            // =====================================================
            // IMAGE -> TESSERACT OCR
            // =====================================================

            if (isImage) {

                text = extractTextWithTesseract(file);

                if (!containsMeaningfulText(text)) {
                    return ResponseEntity.badRequest()
                            .body(Map.of(
                                    "error",
                                    "No readable text was found in this image. Please upload an image containing clear text."
                            ));
                }

            }

            // =====================================================
            // PDF / PPT / PPTX / TXT -> APACHE TIKA
            // =====================================================

            else {

                text = tika.parseToString(
                        file.getInputStream()
                );

                if (text == null || text.trim().isEmpty()) {
                    return ResponseEntity.badRequest()
                            .body(Map.of(
                                    "error",
                                    "No readable text was found in this document."
                            ));
                }
            }

            text = cleanText(text);

            // =====================================================
            // SUMMARY
            // =====================================================

            String summary =
                    createSummary(text, length);

            // =====================================================
            // KEY POINTS
            // =====================================================

            List<String> keyPoints =
                    createKeyPoints(text);

            // =====================================================
            // SUGGESTIONS
            // =====================================================

            List<String> suggestions =
                    createSuggestions(text);

            // =====================================================
            // RESPONSE
            // =====================================================

            Map<String, Object> result =
                    new LinkedHashMap<>();

            result.put(
                    "summary",
                    summary
            );

            result.put(
                    "keyPoints",
                    keyPoints
            );

            result.put(
                    "suggestions",
                    suggestions
            );

            return ResponseEntity.ok(result);

        } catch (Exception e) {

            e.printStackTrace();

            return ResponseEntity
                    .internalServerError()
                    .body(Map.of(
                            "error",
                            "Error processing document: "
                                    + e.getClass().getSimpleName()
                                    + " - "
                                    + (
                                    e.getMessage() == null
                                            ? "Unknown error"
                                            : e.getMessage()
                            )
                    ));
        }
    }

    // =============================================================
    // TESSERACT COMMAND-LINE OCR
    // =============================================================

    private String extractTextWithTesseract(
            MultipartFile file) throws Exception {

        if (!Files.exists(
                new File(TESSERACT_PATH).toPath())) {

            throw new IllegalStateException(
                    "Tesseract was not found at: "
                            + TESSERACT_PATH
            );
        }

        File languageFile =
                new File(
                        TESSDATA_PATH
                                + "\\eng.traineddata"
                );

        if (!languageFile.exists()) {

            throw new IllegalStateException(
                    "English Tesseract language file was not found at: "
                            + languageFile.getAbsolutePath()
            );
        }

        String originalName =
                file.getOriginalFilename();

        String extension = ".png";

        if (originalName != null
                && originalName.toLowerCase().endsWith(".jpg")) {

            extension = ".jpg";

        } else if (originalName != null
                && originalName.toLowerCase().endsWith(".jpeg")) {

            extension = ".jpg";
        }

        File inputImage =
                File.createTempFile(
                        "document-ocr-",
                        extension
                );

        File outputBase =
                File.createTempFile(
                        "document-ocr-output-",
                        ""
                );

        Files.deleteIfExists(
                outputBase.toPath()
        );

        File outputText =
                new File(
                        outputBase.getAbsolutePath()
                                + ".txt"
                );

        try {

            BufferedImage originalImage =
                    ImageIO.read(
                            file.getInputStream()
                    );

            if (originalImage == null) {

                throw new IllegalArgumentException(
                        "The uploaded image could not be read."
                );
            }

            // Convert to RGB
            BufferedImage rgbImage =
                    new BufferedImage(
                            originalImage.getWidth(),
                            originalImage.getHeight(),
                            BufferedImage.TYPE_INT_RGB
                    );

            Graphics2D graphics =
                    rgbImage.createGraphics();

            graphics.drawImage(
                    originalImage,
                    0,
                    0,
                    null
            );

            graphics.dispose();

            // Enlarge small images
            int width =
                    rgbImage.getWidth();

            int height =
                    rgbImage.getHeight();

            if (width < 1600) {

                double scale =
                        1600.0 / width;

                int newWidth =
                        1600;

                int newHeight =
                        Math.max(
                                1,
                                (int) (height * scale)
                        );

                Image resized =
                        rgbImage.getScaledInstance(
                                newWidth,
                                newHeight,
                                Image.SCALE_SMOOTH
                        );

                BufferedImage resizedImage =
                        new BufferedImage(
                                newWidth,
                                newHeight,
                                BufferedImage.TYPE_INT_RGB
                        );

                Graphics2D resizeGraphics =
                        resizedImage.createGraphics();

                resizeGraphics.drawImage(
                        resized,
                        0,
                        0,
                        null
                );

                resizeGraphics.dispose();

                rgbImage =
                        resizedImage;
            }

            // Save standard PNG for Tesseract
            ImageIO.write(
                    rgbImage,
                    "png",
                    inputImage
            );

            List<String> command =
                    new ArrayList<>();

            command.add(TESSERACT_PATH);
            command.add(inputImage.getAbsolutePath());
            command.add(outputBase.getAbsolutePath());
            command.add("--tessdata-dir");
            command.add(TESSDATA_PATH);
            command.add("-l");
            command.add("eng");
            command.add("--psm");
            command.add("6");
            command.add("quiet");

            ProcessBuilder processBuilder =
                    new ProcessBuilder(command);

            processBuilder.redirectErrorStream(true);

            Process process =
                    processBuilder.start();

            boolean finished =
                    process.waitFor(
                            60,
                            TimeUnit.SECONDS
                    );

            String processOutput =
                    new String(
                            process.getInputStream().readAllBytes(),
                            StandardCharsets.UTF_8
                    );

            if (!finished) {

                process.destroyForcibly();

                throw new IllegalStateException(
                        "Tesseract OCR timed out."
                );
            }

            if (process.exitValue() != 0) {

                throw new IllegalStateException(
                        "Tesseract OCR failed: "
                                + processOutput
                );
            }

            if (!outputText.exists()) {

                throw new IllegalStateException(
                        "Tesseract did not create an OCR output file."
                );
            }

            return Files.readString(
                    outputText.toPath(),
                    StandardCharsets.UTF_8
            );

        } finally {

            Files.deleteIfExists(
                    inputImage.toPath()
            );

            Files.deleteIfExists(
                    outputText.toPath()
            );

            Files.deleteIfExists(
                    outputBase.toPath()
            );
        }
    }

    // =============================================================
    // CHECK FOR MEANINGFUL OCR TEXT
    // =============================================================

    private boolean containsMeaningfulText(
            String text) {

        if (text == null || text.trim().isEmpty()) {
            return false;
        }

        String cleaned =
                text.trim();

        String[] words =
                cleaned.split("\\s+");

        int meaningfulWords = 0;

        for (String word : words) {

            String letters =
                    word.replaceAll(
                            "[^A-Za-z]",
                            ""
                    );

            if (letters.length() >= 3) {

                if (letters.matches(
                        ".*[AEIOUaeiou].*")) {

                    meaningfulWords++;
                }
            }
        }

        return meaningfulWords >= 2;
    }

    // =============================================================
    // CLEAN TEXT
    // =============================================================

    private String cleanText(
            String text) {

        return text
                .replace("\r", " ")
                .replace("\n", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    // =============================================================
    // GET SENTENCES
    // =============================================================

    private String[] getSentences(
            String text) {

        String[] sentences =
                text.split(
                        "(?<=[.!?])\\s+"
                );

        List<String> valid =
                new ArrayList<>();

        for (String sentence :
                sentences) {

            String cleaned =
                    sentence.trim();

            if (!cleaned.isEmpty()) {
                valid.add(cleaned);
            }
        }

        if (valid.isEmpty()) {
            return new String[]{text};
        }

        return valid.toArray(
                new String[0]
        );
    }

    // =============================================================
    // SMART SUMMARY
    // =============================================================

    private String createSummary(
            String text,
            String length) {

        String[] sentences =
                getSentences(text);

        if (sentences.length == 0) {
            return text;
        }

        int sentenceLimit;

        if ("short".equalsIgnoreCase(length)) {

            sentenceLimit = 3;

        } else if ("long".equalsIgnoreCase(length)) {

            sentenceLimit = 10;

        } else {

            sentenceLimit = 5;
        }

        sentenceLimit =
                Math.min(
                        sentenceLimit,
                        sentences.length
                );

        // ---------------------------------------------------------
        // Calculate word frequency
        // ---------------------------------------------------------

        Map<String, Integer> wordFrequency =
                new LinkedHashMap<>();

        for (String sentence :
                sentences) {

            String[] words =
                    sentence
                            .toLowerCase()
                            .replaceAll(
                                    "[^a-zA-Z0-9 ]",
                                    ""
                            )
                            .split("\\s+");

            for (String word :
                    words) {

                if (word.length() < 3) {
                    continue;
                }

                wordFrequency.put(
                        word,
                        wordFrequency.getOrDefault(
                                word,
                                0
                        ) + 1
                );
            }
        }

        // ---------------------------------------------------------
        // Score each sentence
        // ---------------------------------------------------------

        List<SentenceScore> scoredSentences =
                new ArrayList<>();

        for (int i = 0;
             i < sentences.length;
             i++) {

            int score =
                    sentenceScore(
                            sentences[i],
                            wordFrequency
                    );

            scoredSentences.add(
                    new SentenceScore(
                            sentences[i],
                            i,
                            score
                    )
            );
        }

        // Highest-scoring sentences first
        scoredSentences.sort(
                Comparator.comparingInt(
                        SentenceScore::score
                ).reversed()
        );

        // ---------------------------------------------------------
        // Select the important sentences
        // ---------------------------------------------------------

        List<SentenceScore> selected =
                new ArrayList<>();

        for (int i = 0;
             i < Math.min(
                     sentenceLimit,
                     scoredSentences.size()
             );
             i++) {

            selected.add(
                    scoredSentences.get(i)
            );
        }

        // Put them back in original order
        selected.sort(
                Comparator.comparingInt(
                        SentenceScore::position
                )
        );

        StringBuilder summary =
                new StringBuilder();

        for (SentenceScore item :
                selected) {

            if (summary.length() > 0) {
                summary.append(" ");
            }

            String sentence =
                    item.text().trim();

            summary.append(sentence);

            if (!sentence.endsWith(".")
                    && !sentence.endsWith("!")
                    && !sentence.endsWith("?")) {

                summary.append(".");
            }
        }

        return summary.toString();
    }

    // =============================================================
    // SCORE SENTENCE
    // =============================================================

    private int sentenceScore(
            String sentence,
            Map<String, Integer> wordFrequency) {

        int score = 0;

        String[] words =
                sentence
                        .toLowerCase()
                        .replaceAll(
                                "[^a-zA-Z0-9 ]",
                                ""
                        )
                        .split("\\s+");

        for (String word :
                words) {

            if (word.length() < 3) {
                continue;
            }

            score +=
                    wordFrequency.getOrDefault(
                            word,
                            0
                    );
        }

        // Small bonus for longer informative sentences
        if (words.length >= 8) {
            score += 2;
        }

        // Prefer sentences with key-information words
        String lowerSentence =
                sentence.toLowerCase();

        String[] importantWords = {
                "important",
                "main",
                "key",
                "because",
                "therefore",
                "provides",
                "includes",
                "requires",
                "used",
                "supports"
        };

        for (String importantWord :
                importantWords) {

            if (lowerSentence.contains(
                    importantWord)) {

                score += 2;
            }
        }

        return score;
    }

    // =============================================================
    // SENTENCE SCORE HOLDER
    // =============================================================

    private record SentenceScore(
            String text,
            int position,
            int score) {
    }

    // =============================================================
    // KEY POINTS
    // =============================================================

    private List<String> createKeyPoints(
            String text) {

        String[] sentences =
                getSentences(text);

        List<String> points =
                new ArrayList<>();

        for (int i = 0;
             i < Math.min(
                     5,
                     sentences.length
             );
             i++) {

            points.add(
                    sentences[i]
            );
        }

        return points;
    }

    // =============================================================
    // SUGGESTIONS
    // =============================================================

    private List<String> createSuggestions(
            String text) {

        List<String> suggestions =
                new ArrayList<>();

        suggestions.add(
                "Review the main concepts mentioned in the document."
        );

        suggestions.add(
                "Focus on important terms, definitions and examples."
        );

        suggestions.add(
                "Use the key points for quick revision."
        );

        if (text.length() > 5000) {

            suggestions.add(
                    "The document is lengthy; review it section by section."
            );
        }

        return suggestions;
    }
}