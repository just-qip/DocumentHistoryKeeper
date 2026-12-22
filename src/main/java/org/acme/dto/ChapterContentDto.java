package org.acme.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.JsonNode;

/**
 * Запрос на автосохранение содержимого главы.
 * Версия при этом НЕ создаётся — это делает отдельный эндпоинт.
 */
public record ChapterContentDto(
        @Size(max = 500) String title,
        @NotNull JsonNode content
) {
}