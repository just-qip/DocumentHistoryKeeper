package org.acme.resource;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.acme.dto.AssetDto;
import org.acme.entity.Account;
import org.acme.entity.Asset;
import org.acme.security.CurrentAccount;
import org.acme.service.AssetService;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

import java.util.List;
import java.util.UUID;

/**
 * REST API для работы с ассетами документа (обложка, иллюстрации).
 */
@Path("/api/writer/documents/{documentId}/assets")
public class AssetResource {

    @Inject
    AssetService assetService;

    @Inject
    CurrentAccount currentAccount;

    /**
     * Список метаданных ассетов документа.
     *
     * @param documentId идентификатор документа
     * @return список метаданных
     */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public List<AssetDto> list(@PathParam("documentId") UUID documentId) {
        Account actor = currentAccount.require();
        return assetService.list(documentId, actor);
    }

    /**
     * Загружает ассет.
     *
     * @param documentId идентификатор документа
     * @param kind       {@code cover} или {@code illustration}
     * @param file       содержимое файла
     * @return DTO созданного ассета
     */
    @POST
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    @Produces(MediaType.APPLICATION_JSON)
    public AssetDto upload(@PathParam("documentId") UUID documentId,
                           @RestForm("kind") String kind,
                           @RestForm("file") FileUpload file) {
        Account actor = currentAccount.require();
        return assetService.upload(documentId, kind, file, actor);
    }

    /**
     * Скачивает ассет.
     *
     * @param documentId идентификатор документа
     * @param assetId    идентификатор ассета
     * @return HTTP-ответ с байтами
     */
    @GET
    @Path("/{assetId}")
    @Produces(MediaType.APPLICATION_OCTET_STREAM)
    public Response download(@PathParam("documentId") UUID documentId,
                             @PathParam("assetId") UUID assetId) {
        Account actor = currentAccount.require();
        Asset asset = assetService.get(documentId, assetId, actor);
        return Response.ok(asset.bytes)
                .header(HttpHeaders.CONTENT_TYPE, asset.mime)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "inline; filename=\"" + asset.kind + "-" + asset.id + "\"")
                .build();
    }

    /**
     * Удаляет ассет.
     *
     * @param documentId идентификатор документа
     * @param assetId    идентификатор ассета
     */
    @DELETE
    @Path("/{assetId}")
    public void delete(@PathParam("documentId") UUID documentId,
                       @PathParam("assetId") UUID assetId) {
        Account actor = currentAccount.require();
        assetService.delete(documentId, assetId, actor);
    }
}