package org.acme.dto;

import org.acme.entity.Asset;

import java.util.UUID;

/**
 * DTO метаданных ассета (без самих байтов).
 * Байты отдаются отдельным эндпоинтом как {@code application/octet-stream}.
 */
public record AssetDto(
        UUID id,
        UUID documentId,
        String kind,
        String mime,
        int sizeBytes
) {

    /**
     * Преобразует сущность ассета в DTO.
     *
     * @param asset сущность ассета
     * @return DTO ассета
     */
    public static AssetDto from(Asset asset) {
        return new AssetDto(
                asset.id,
                asset.document.id,
                asset.kind,
                asset.mime,
                asset.bytes.length
        );
    }
}