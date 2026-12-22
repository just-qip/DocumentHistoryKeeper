package org.acme.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Запрос на запуск экспорта документа в типографский формат.
 */
public record ExportRequest(
        @NotBlank @Size(max = 64) String profile
) {
}