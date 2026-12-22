package org.acme.resource;

import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.HttpHeaders;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.acme.dto.ExportJobDto;
import org.acme.dto.ExportRequest;
import org.acme.entity.Account;
import org.acme.security.CurrentAccount;
import org.acme.service.ExportService;

import java.util.UUID;

/**
 * REST API для запуска и получения результатов экспорта.
 */
@Path("/api/writer/documents/{documentId}/export")
public class ExportResource {

    /** Константа для MIME-типа PDF. */
    private static final String APPLICATION_PDF = "application/pdf";

    @Inject
    ExportService exportService;

    @Inject
    CurrentAccount currentAccount;

    /**
     * Запускает задание на экспорт.
     *
     * @param documentId идентификатор документа
     * @param request    параметры экспорта
     * @return созданное задание
     */
    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public ExportJobDto start(@PathParam("documentId") UUID documentId,
                              @Valid ExportRequest request) {
        Account actor = currentAccount.require();
        return exportService.enqueue(documentId, request.profile(), actor);
    }

    /**
     * Возвращает статус задания.
     *
     * @param documentId идентификатор документа
     * @param jobId      идентификатор задания
     * @return текущий статус
     */
    @GET
    @Path("/{jobId}")
    @Produces(MediaType.APPLICATION_JSON)
    public ExportJobDto status(@PathParam("documentId") UUID documentId,
                               @PathParam("jobId") UUID jobId) {
        Account actor = currentAccount.require();
        return exportService.getStatus(documentId, jobId, actor);
    }

    /**
     * Скачивает готовый PDF.
     *
     * @param documentId идентификатор документа
     * @param jobId      идентификатор задания
     * @return HTTP-ответ с PDF
     */
    @GET
    @Path("/{jobId}/pdf")
    @Produces(APPLICATION_PDF)
    public Response download(@PathParam("documentId") UUID documentId,
                             @PathParam("jobId") UUID jobId) {
        Account actor = currentAccount.require();
        byte[] pdf = exportService.getPdf(documentId, jobId, actor);
        return Response.ok(pdf)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"export-" + jobId + ".pdf\"")
                .build();
    }
}