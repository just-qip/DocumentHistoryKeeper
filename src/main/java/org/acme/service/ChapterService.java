package org.acme.service;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.NotFoundException;
import org.acme.dto.ChapterContentDto;
import org.acme.dto.ChapterCreateDto;
import org.acme.dto.ChapterDto;
import org.acme.dto.ChapterVersionDto;
import org.acme.entity.Account;
import org.acme.entity.Chapter;
import org.acme.entity.ChapterVersion;
import org.acme.entity.Document;
import org.acme.enums.EventType;
import org.acme.enums.ProjectRole;
import org.acme.util.HashUtil;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;

import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Сервис работы с главами документов-книг.
 */
@ApplicationScoped
public class ChapterService {

    @Inject
    WriterAccessGuard guard;

    @Inject
    EventService eventService;

    /**
     * Список глав документа.
     *
     * @param documentId идентификатор документа
     * @param actor      текущий пользователь
     * @return список DTO глав
     */
    @Transactional
    public List<ChapterDto> listByDocument(UUID documentId, Account actor) {
        guard.require(actor, documentId, ProjectRole.VIEWER);
        List<Chapter> chapters = Chapter
                .list("document.id = ?1 order by orderIndex", documentId);
        return chapters.stream()
                .map(ChapterDto::from)
                .toList();
    }

    /**
     * Создаёт новую пустую главу.
     *
     * @param documentId идентификатор документа
     * @param dto        данные главы
     * @param actor      автор главы
     * @return DTO созданной главы
     */
    @Transactional
    public ChapterDto create(UUID documentId, ChapterCreateDto dto, Account actor) {
        Document doc = guard.require(actor, documentId, ProjectRole.EDITOR);

        int order = dto.orderIndex() != null
                ? dto.orderIndex()
                : computeNextOrder(documentId);

        JsonNode emptyContent = JsonNodeFactory.instance.arrayNode();
        Instant now = Instant.now();

        Chapter chapter = new Chapter();
        chapter.document = doc;
        chapter.orderIndex = order;
        chapter.title = dto.title();
        chapter.content = emptyContent;
        chapter.contentHash = hashContent(emptyContent);
        chapter.createdAt = now;
        chapter.updatedAt = now;
        chapter.updatedBy = actor;
        chapter.persist();

        doc.updatedAt = now;

        recordChapterEvent(chapter, EventType.CHAPTER_CREATED, actor, Map.of());

        return ChapterDto.from(chapter);
    }

    /**
     * Автосохранение главы. Версия НЕ создаётся.
     *
     * @param documentId идентификатор документа
     * @param chapterId  идентификатор главы
     * @param dto        новое содержимое
     * @param actor      кто сохраняет
     * @return DTO обновлённой главы
     */
    @Transactional
    public ChapterDto saveDraft(UUID documentId, UUID chapterId, ChapterContentDto dto, Account actor) {
        guard.require(actor, documentId, ProjectRole.EDITOR);
        Chapter chapter = findChapter(documentId, chapterId);

        byte[] newHash = hashContent(dto.content());
        boolean contentChanged = !Arrays.equals(newHash, chapter.contentHash);
        boolean titleChanged = dto.title() != null && !dto.title().equals(chapter.title);

        if (!contentChanged && !titleChanged) {
            return ChapterDto.from(chapter);
        }

        if (titleChanged) {
            chapter.title = dto.title();
        }
        chapter.content = dto.content();
        chapter.contentHash = newHash;
        chapter.updatedAt = Instant.now();
        chapter.updatedBy = actor;

        chapter.document.updatedAt = chapter.updatedAt;

        Map<String, Object> payload = new HashMap<>();
        payload.put("changed", contentChanged ? "content" : "title");
        recordChapterEvent(chapter, EventType.CHAPTER_SAVED, actor, payload);

        return ChapterDto.from(chapter);
    }

    /**
     * Явное создание версии-снимка главы.
     *
     * <p>SpotBugs {@code UC_USELESS_OBJECT} подавляем: {@code v} создаётся,
     * заполняется и персистится, а затем читается в DTO-конвертере и для payload.
     * SpotBugs не понимает семантику Panache {@code persist()} и видит «бесполезный»
     * объект, тогда как на деле он записывается в БД и его поля читаются.</p>
     *
     * @param documentId идентификатор документа
     * @param chapterId  идентификатор главы
     * @param actor      автор снимка
     * @return DTO созданной версии
     */
    @SuppressFBWarnings(
            value = "UC_USELESS_OBJECT",
            justification = "SpotBugs does not understand Panache persist() side effects; "
                    + "entity is written to DB and fields are read back for DTO and event payload"
    )
    @Transactional
    public ChapterVersionDto createVersion(UUID documentId, UUID chapterId, Account actor) {
        guard.require(actor, documentId, ProjectRole.EDITOR);

        ChapterVersion v = new ChapterVersion();
        v.chapter = findChapter(documentId, chapterId);
        v.version = (int) ChapterVersion.count("chapter.id", chapterId) + 1;
        v.content = v.chapter.content;
        v.contentHash = v.chapter.contentHash;
        v.author = actor;
        v.createdAt = Instant.now();
        v.persist();

        Map<String, Object> payload = new HashMap<>();
        payload.put("version", v.version);
        recordChapterEvent(v.chapter, EventType.CHAPTER_VERSION_CREATED, actor, payload);

        return ChapterVersionDto.from(v);
    }

    /**
     * Список версий главы.
     *
     * @param documentId идентификатор документа
     * @param chapterId  идентификатор главы
     * @param actor      текущий пользователь
     * @return список DTO версий
     */
    @Transactional
    public List<ChapterVersionDto> listVersions(UUID documentId, UUID chapterId, Account actor) {
        guard.require(actor, documentId, ProjectRole.VIEWER);
        findChapter(documentId, chapterId);
        List<ChapterVersion> versions = ChapterVersion
                .list("chapter.id = ?1 order by version desc", chapterId);
        return versions.stream()
                .map(ChapterVersionDto::from)
                .toList();
    }

    /**
     * Удаляет главу и все её версии.
     *
     * @param documentId идентификатор документа
     * @param chapterId  идентификатор главы
     * @param actor      кто удаляет
     */
    @Transactional
    public void delete(UUID documentId, UUID chapterId, Account actor) {
        guard.require(actor, documentId, ProjectRole.EDITOR);
        Chapter chapter = findChapter(documentId, chapterId);

        Map<String, Object> payload = new HashMap<>();
        payload.put("title", chapter.title);
        recordChapterEvent(chapter, EventType.CHAPTER_DELETED, actor, payload);

        chapter.document.updatedAt = Instant.now();
        chapter.delete();
    }

    private Chapter findChapter(UUID documentId, UUID chapterId) {
        Chapter chapter = Chapter.findById(chapterId);
        if (chapter == null || !chapter.document.id.equals(documentId)) {
            throw new NotFoundException("Chapter not found: " + chapterId);
        }
        return chapter;
    }

    private int computeNextOrder(UUID documentId) {
        Chapter last = Chapter
                .find("document.id = ?1 order by orderIndex desc", documentId)
                .firstResult();
        return last == null ? 0 : last.orderIndex + 1;
    }

    private byte[] hashContent(JsonNode content) {
        return HashUtil.sha256CanonicalJson(content);
    }

    /**
     * Записывает событие аудита по главе через {@link EventService#append}.
     * {@code versionId = null} — события глав не привязаны к {@code document_versions}.
     *
     * @param chapter глава
     * @param type    тип события
     * @param actor   актор
     * @param payload данные события (сериализуется ObjectMapper'ом с сортировкой ключей)
     */
    private void recordChapterEvent(Chapter chapter, EventType type,
                                    Account actor, Map<String, Object> payload) {
        eventService.append(
                chapter.document.id,
                chapter.document.project.id,
                null,
                type,
                actor,
                payload
        );
    }
}