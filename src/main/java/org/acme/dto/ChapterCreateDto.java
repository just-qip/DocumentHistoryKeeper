package org.acme.dto;

import jakarta.validation.constraints.Size;

/**
 * Запрос на создание новой главы.
 * {@code orderIndex} опционален: если не задан, вычисляется как MAX+1.
 */
public record ChapterCreateDto(
        @Size(max = 500) String title,
        Integer orderIndex
) {
}