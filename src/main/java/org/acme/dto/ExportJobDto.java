package org.acme.dto;

import org.acme.entity.ExportJob;
import org.acme.enums.ExportStatus;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * DTO задания на экспорт.
 */
public record ExportJobDto(
        UUID id,
        UUID documentId,
        String profile,
        ExportStatus status,
        JsonNode preflightReport,
        String errorMessage,
        Instant createdAt,
        Instant startedAt,
        Instant finishedAt
) {

    /**
     * Преобразует сущность задания в DTO.
     *
     * @param job сущность задания
     * @return DTO задания
     */
    public static ExportJobDto from(ExportJob job) {
        return new ExportJobDto(
                job.id,
                job.document.id,
                job.profile,
                job.status,
                job.preflightReport,
                job.errorMessage,
                job.createdAt,
                job.startedAt,
                job.finishedAt
        );
    }
}