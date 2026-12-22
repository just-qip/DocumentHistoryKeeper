package org.acme.dto;

import org.acme.entity.Chapter;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO текущей (draft) версии главы.
 */
public record ChapterDto(
        UUID id,
        UUID documentId,
        int orderIndex,
        String title,
        JsonNode content,
        Instant updatedAt
) {

    /**
     * Преобразует сущность главы в DTO.
     *
     * @param chapter сущность главы
     * @return DTO главы
     */
    public static ChapterDto from(Chapter chapter) {
        return new ChapterDto(
                chapter.id,
                chapter.document.id,
                chapter.orderIndex,
                chapter.title,
                chapter.content,
                chapter.updatedAt
        );
    }
}