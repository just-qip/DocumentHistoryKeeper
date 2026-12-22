package org.acme.dto;

import org.acme.entity.ChapterVersion;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO неизменяемой версии главы.
 */
public record ChapterVersionDto(
        UUID id,
        UUID chapterId,
        int version,
        JsonNode content,
        Instant createdAt
) {

    /**
     * Преобразует сущность версии главы в DTO.
     *
     * @param v сущность версии
     * @return DTO версии
     */
    public static ChapterVersionDto from(ChapterVersion v) {
        return new ChapterVersionDto(
                v.id,
                v.chapter.id,
                v.version,
                v.content,
                v.createdAt
        );
    }
}