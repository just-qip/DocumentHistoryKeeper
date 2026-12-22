package org.acme.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.BadRequestException;
import jakarta.ws.rs.NotFoundException;
import org.acme.dto.AssetDto;
import org.acme.entity.Account;
import org.acme.entity.Asset;
import org.acme.entity.Document;
import org.acme.enums.ProjectRole;
import org.acme.util.HashUtil;
import org.jboss.resteasy.reactive.multipart.FileUpload;

import java.io.IOException;
import java.nio.file.Files;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Сервис ассетов документа: обложка и иллюстрации.
 */
@ApplicationScoped
public class AssetService {

    private static final Set<String> COVER_MIMES = Set.of("image/png", "image/jpeg", "image/webp");
    private static final Set<String> ILLUSTRATION_MIMES = Set.of("image/png", "image/jpeg", "image/webp", "image/gif");
    private static final int MAX_COVER_BYTES = 2 * 1024 * 1024;
    private static final int MAX_ILLUSTRATION_BYTES = 10 * 1024 * 1024;

    @Inject
    WriterAccessGuard guard;

    /**
     * Список ассетов документа.
     *
     * @param documentId идентификатор документа
     * @param actor      текущий пользователь
     * @return список метаданных
     */
    @Transactional
    public List<AssetDto> list(UUID documentId, Account actor) {
        guard.require(actor, documentId, ProjectRole.VIEWER);
        return Asset.<Asset>list("document.id = ?1 order by kind", documentId).stream()
                .map(AssetDto::from)
                .toList();
    }

    /**
     * Загружает ассет. Если {@code kind = cover} — старый cover документа заменяется.
     *
     * @param documentId идентификатор документа
     * @param kind       {@code cover} или {@code illustration}
     * @param file       загруженный файл
     * @param actor      текущий пользователь
     * @return DTO созданного ассета
     */
    @Transactional
    public AssetDto upload(UUID documentId, String kind, FileUpload file, Account actor) {
        Document doc = guard.require(actor, documentId, ProjectRole.EDITOR);

        if (!"cover".equals(kind) && !"illustration".equals(kind)) {
            throw new BadRequestException("kind must be 'cover' or 'illustration'");
        }
        if (file == null) {
            throw new BadRequestException("file is required");
        }

        String mime = file.contentType();
        Set<String> allowed = "cover".equals(kind) ? COVER_MIMES : ILLUSTRATION_MIMES;
        if (mime == null || !allowed.contains(mime)) {
            throw new BadRequestException("unsupported mime: " + mime);
        }

        int maxBytes = "cover".equals(kind) ? MAX_COVER_BYTES : MAX_ILLUSTRATION_BYTES;
        long size = file.size();
        if (size <= 0 || size > maxBytes) {
            throw new BadRequestException("file size out of range: " + size);
        }

        byte[] data;
        try {
            data = Files.readAllBytes(file.uploadedFile());
        } catch (IOException e) {
            throw new BadRequestException("failed to read uploaded file");
        }

        if ("cover".equals(kind)) {
            // Заменяем существующую обложку.
            Asset.delete("document.id = ?1 and kind = 'cover'", documentId);
        }

        Asset asset = new Asset();
        asset.document = doc;
        asset.kind = kind;
        asset.mime = mime;
        asset.bytes = data;
        asset.sha256 = HashUtil.sha256(data);
        asset.createdAt = Instant.now();
        asset.persist();

        return AssetDto.from(asset);
    }

    /**
     * Возвращает ассет (с байтами) для скачивания.
     *
     * @param documentId идентификатор документа
     * @param assetId    идентификатор ассета
     * @param actor      текущий пользователь
     * @return сущность ассета
     */
    @Transactional
    public Asset get(UUID documentId, UUID assetId, Account actor) {
        guard.require(actor, documentId, ProjectRole.VIEWER);
        Asset asset = Asset.findById(assetId);
        if (asset == null || !asset.document.id.equals(documentId)) {
            throw new NotFoundException("Asset not found: " + assetId);
        }
        return asset;
    }

    /**
     * Удаляет ассет.
     *
     * @param documentId идентификатор документа
     * @param assetId    идентификатор ассета
     * @param actor      текущий пользователь
     */
    @Transactional
    public void delete(UUID documentId, UUID assetId, Account actor) {
        guard.require(actor, documentId, ProjectRole.EDITOR);
        Asset asset = Asset.findById(assetId);
        if (asset == null || !asset.document.id.equals(documentId)) {
            throw new NotFoundException("Asset not found: " + assetId);
        }
        asset.delete();
    }
}