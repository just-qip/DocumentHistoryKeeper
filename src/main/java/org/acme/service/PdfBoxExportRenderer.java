package org.acme.service;

import jakarta.enterprise.context.ApplicationScoped;
import org.acme.entity.Chapter;
import org.acme.entity.Document;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Рендерер PDF на Apache PDFBox.
 * <p>Поддерживает кириллицу через встроенный TTF-шрифт
 * {@code /fonts/DejaVuSans.ttf} в classpath. Кириллица обязательна,
 * т.к. стандартные 14 шрифтов PDF её не содержат.</p>
 */
@ApplicationScoped
public class PdfBoxExportRenderer implements ExportRenderer {

    /** Имя шрифта в classpath. */
    private static final String FONT_RESOURCE = "/fonts/DejaVuSans.ttf";

    /** Профиль печати: размер страницы + поля + типографика. */
    private record PrintProfile(
            PDRectangle pageSize,
            float marginTop,
            float marginRight,
            float marginBottom,
            float marginLeft,
            float fontSize,
            float lineSpacing
    ) {
    }

    private static final Map<String, PrintProfile> PROFILES = Map.of(
            "a5-paperback", new PrintProfile(
                    PDRectangle.A5, 20f, 15f, 20f, 15f, 10.5f, 1.4f),
            "a4", new PrintProfile(
                    PDRectangle.A4, 25f, 20f, 25f, 20f, 11f, 1.4f),
            "book-60x90", new PrintProfile(
                    new PDRectangle(60 * 28.3465f, 90 * 28.3465f),
                    30f, 25f, 30f, 25f, 12f, 1.45f)
    );

    private static final String DEFAULT_PROFILE = "a5-paperback";

    @Override
    public RenderResult render(Document document, List<Chapter> chapters, String profile) {
        PrintProfile p = PROFILES.get(profile);
        if (p == null) {
            p = PROFILES.get(DEFAULT_PROFILE);
        }

        try (PDDocument pdf = new PDDocument()) {
            PDType0Font font = loadFont(pdf);

            PDPage page = new PDPage(p.pageSize());
            pdf.addPage(page);
            PDPageContentStream stream = new PDPageContentStream(pdf, page);

            float y = p.pageSize().getHeight() - p.marginTop();
            float left = p.marginLeft();
            float contentWidth = p.pageSize().getWidth() - p.marginLeft() - p.marginRight();

            // Заголовок книги
            y = writeText(stream, pdf, font, p, document.title != null ? document.title : "Untitled",
                    p.fontSize() + 6, y, left);

            // Главы
            for (Chapter ch : chapters) {
                if (y - p.fontSize() * p.lineSpacing() * 3 < p.marginBottom()) {
                    stream.close();
                    page = new PDPage(p.pageSize());
                    pdf.addPage(page);
                    stream = new PDPageContentStream(pdf, page);
                    y = p.pageSize().getHeight() - p.marginTop();
                }

                y = writeText(stream, pdf, font, p,
                        ch.title != null ? ch.title : "Chapter",
                        p.fontSize() + 3, y, left);

                for (String paragraph : extractParagraphs(ch.content)) {
                    List<String> lines = wrapText(paragraph, font, p.fontSize(), contentWidth);
                    for (String line : lines) {
                        if (y - p.fontSize() * p.lineSpacing() < p.marginBottom()) {
                            stream.close();
                            page = new PDPage(p.pageSize());
                            pdf.addPage(page);
                            stream = new PDPageContentStream(pdf, page);
                            y = p.pageSize().getHeight() - p.marginTop();
                        }
                        y = writeText(stream, pdf, font, p, line, p.fontSize(), y, left);
                    }
                    y -= p.fontSize() * p.lineSpacing() * 0.5f;
                }
                y -= p.fontSize() * p.lineSpacing() * 2f;
            }
            stream.close();

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            pdf.save(out);

            ObjectNode report = JsonNodeFactory.instance.objectNode();
            report.put("status", "ok");
            report.put("profile", profile);
            report.put("chapters", chapters.size());
            report.put("pages", pdf.getNumberOfPages());
            report.put("font", font.getName());
            report.put("templateVersion", "v1");

            return new RenderResult(out.toByteArray(), report);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to render PDF", e);
        }
    }

    private PDType0Font loadFont(PDDocument pdf) throws IOException {
        try (InputStream ttf = getClass().getResourceAsStream(FONT_RESOURCE)) {
            if (ttf == null) {
                throw new IllegalStateException(
                        "Font not found in classpath: " + FONT_RESOURCE
                                + ". Положите DejaVuSans.ttf в src/main/resources/fonts/");
            }
            return PDType0Font.load(pdf, ttf);
        }
    }

    /**
     * Пишет одну строку, возвращает новую координату {@code y} для следующей строки.
     */
    private float writeText(PDPageContentStream stream, PDDocument pdf, PDType0Font font,
                            PrintProfile p, String text, float fontSize, float y, float x)
            throws IOException {
        if (text == null || text.isEmpty()) {
            return y - fontSize * p.lineSpacing();
        }
        stream.beginText();
        stream.setFont(font, fontSize);
        stream.newLineAtOffset(x, y - fontSize);
        stream.showText(text);
        stream.endText();
        return y - fontSize * p.lineSpacing();
    }

    private List<String> extractParagraphs(JsonNode content) {
        List<String> result = new ArrayList<>();
        if (content == null || !content.isArray()) return result;
        for (JsonNode block : content) {
            JsonNode text = block.get("text");
            if (text != null && !text.isNull()) {
                String s = text.asText("");
                if (!s.isBlank()) {
                    result.add(s);
                }
            }
        }
        return result;
    }

    private List<String> wrapText(String text, PDType0Font font, float fontSize, float maxWidth)
            throws IOException {
        List<String> lines = new ArrayList<>();
        String[] words = text.split("\\s+");
        StringBuilder current = new StringBuilder();

        for (String word : words) {
            String candidate = current.length() == 0 ? word : current + " " + word;
            float width = font.getStringWidth(candidate) / 1000f * fontSize;
            if (width <= maxWidth) {
                if (current.length() == 0) {
                    current.append(word);
                } else {
                    current.append(' ').append(word);
                }
            } else {
                if (current.length() > 0) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    // Одно слово длиннее строки — редко, но бывает (URL, длинные термины).
                    lines.add(word);
                }
            }
        }
        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }
}