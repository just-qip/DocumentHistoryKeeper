package org.acme.resource;

import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.acme.dto.ChapterContentDto;
import org.acme.dto.ChapterCreateDto;
import org.acme.dto.ChapterDto;
import org.acme.dto.ChapterVersionDto;
import org.acme.entity.Account;
import org.acme.security.CurrentAccount;
import org.acme.service.ChapterService;

import java.util.List;
import java.util.UUID;

/**
 * REST API для работы с главами документов-книг.
 */
@Path("/api/writer/documents/{documentId}/chapters")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class ChapterResource {

    @Inject
    ChapterService chapterService;

    @Inject
    CurrentAccount currentAccount;

    /**
     * Список глав документа.
     *
     * @param documentId идентификатор документа
     * @return список глав
     */
    @GET
    public List<ChapterDto> list(@PathParam("documentId") UUID documentId) {
        Account actor = currentAccount.require();
        return chapterService.listByDocument(documentId, actor);
    }

    /**
     * Создаёт новую главу.
     *
     * @param documentId идентификатор документа
     * @param dto        данные главы
     * @return созданная глава
     */
    @POST
    public ChapterDto create(@PathParam("documentId") UUID documentId,
                             @Valid ChapterCreateDto dto) {
        Account actor = currentAccount.require();
        return chapterService.create(documentId, dto, actor);
    }

    /**
     * Автосохранение главы.
     *
     * @param documentId идентификатор документа
     * @param chapterId  идентификатор главы
     * @param dto        новое содержимое
     * @return обновлённая глава
     */
    @PUT
    @Path("/{chapterId}")
    public ChapterDto save(@PathParam("documentId") UUID documentId,
                           @PathParam("chapterId") UUID chapterId,
                           @Valid ChapterContentDto dto) {
        Account actor = currentAccount.require();
        return chapterService.saveDraft(documentId, chapterId, dto, actor);
    }

    /**
     * Удаляет главу.
     *
     * @param documentId идентификатор документа
     * @param chapterId  идентификатор главы
     */
    @DELETE
    @Path("/{chapterId}")
    public void delete(@PathParam("documentId") UUID documentId,
                       @PathParam("chapterId") UUID chapterId) {
        Account actor = currentAccount.require();
        chapterService.delete(documentId, chapterId, actor);
    }

    /**
     * Создаёт неизменяемую версию-снимок главы.
     *
     * @param documentId идентификатор документа
     * @param chapterId  идентификатор главы
     * @return созданная версия
     */
    @POST
    @Path("/{chapterId}/versions")
    public ChapterVersionDto snapshot(@PathParam("documentId") UUID documentId,
                                      @PathParam("chapterId") UUID chapterId) {
        Account actor = currentAccount.require();
        return chapterService.createVersion(documentId, chapterId, actor);
    }

    /**
     * Список версий главы.
     *
     * @param documentId идентификатор документа
     * @param chapterId  идентификатор главы
     * @return список версий
     */
    @GET
    @Path("/{chapterId}/versions")
    public List<ChapterVersionDto> versions(@PathParam("documentId") UUID documentId,
                                            @PathParam("chapterId") UUID chapterId) {
        Account actor = currentAccount.require();
        return chapterService.listVersions(documentId, chapterId, actor);
    }
}