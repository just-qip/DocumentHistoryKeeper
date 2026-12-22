package org.acme.service;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.acme.entity.Chapter;
import org.acme.entity.Document;
import tools.jackson.databind.JsonNode;

import java.util.List;

/**
 * Контракт рендерера типографского PDF.
 */
public interface ExportRenderer {

    /**
     * Собирает PDF и отчёт preflight.
     *
     * @param document  документ
     * @param chapters  главы в порядке {@code orderIndex}
     * @param profile   профиль печати
     * @return результат рендера
     */
    RenderResult render(Document document, List<Chapter> chapters, String profile);

    /**
     * Результат рендера.
     * <p>Подавляем {@code EI_EXPOSE_REP}/{@code EI_EXPOSE_REP2}:
     * PDF-байты передаются в HTTP-ответ один раз, defensive copy удвоит память,
     * а {@code JsonNode} считается неизменяемым по соглашению.</p>
     *
     * @param pdf              готовый PDF
     * @param preflightReport  отчёт preflight
     */
    @SuppressFBWarnings(
            value = {"EI_EXPOSE_REP", "EI_EXPOSE_REP2"},
            justification = "PDF is streamed to HTTP response once; "
                    + "defensive clone would double memory; JsonNode is immutable by convention"
    )
    record RenderResult(byte[] pdf, JsonNode preflightReport) {
    }
}