package org.acme.service;

import io.quarkus.narayana.jta.QuarkusTransaction;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.NotFoundException;
import org.acme.dto.ExportJobDto;
import org.acme.entity.Account;
import org.acme.entity.Chapter;
import org.acme.entity.Document;
import org.acme.entity.ExportJob;
import org.acme.enums.EventType;
import org.acme.enums.ExportStatus;
import org.acme.enums.ProjectRole;
import org.eclipse.microprofile.context.ManagedExecutor;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Сервис асинхронного экспорта документов в типографский PDF.
 */
@ApplicationScoped
public class ExportService {

    private static final Logger LOG = Logger.getLogger(ExportService.class);
    private static final int MAX_ERROR_LENGTH = 2000;
    private static final String TEMPLATE_VERSION = "v1";

    @Inject
    ExportRenderer renderer;

    @Inject
    ManagedExecutor executor;

    @Inject
    WriterAccessGuard guard;

    @Inject
    EventService eventService;

    /**
     * Создаёт задание и отправляет его на асинхронное выполнение.
     *
     * @param documentId идентификатор документа
     * @param profile    профиль печати
     * @param actor      кто запустил экспорт
     * @return DTO созданного задания
     */
    public ExportJobDto enqueue(UUID documentId, String profile, Account actor) {
        ExportJobDto job = QuarkusTransaction
                .requiringNew()
                .call(() -> doCreateJob(documentId, profile, actor));
        executor.submit(() -> runJob(job.id()));
        return job;
    }

    /**
     * Возвращает текущий статус задания.
     *
     * @param documentId идентификатор документа
     * @param jobId      идентификатор задания
     * @param actor      текущий пользователь
     * @return DTO задания
     */
    @Transactional
    public ExportJobDto getStatus(UUID documentId, UUID jobId, Account actor) {
        guard.require(actor, documentId, ProjectRole.VIEWER);
        return ExportJobDto.from(findJob(documentId, jobId));
    }

    /**
     * Возвращает готовый PDF.
     *
     * @param documentId идентификатор документа
     * @param jobId      идентификатор задания
     * @param actor      текущий пользователь
     * @return байты PDF
     */
    @Transactional
    public byte[] getPdf(UUID documentId, UUID jobId, Account actor) {
        guard.require(actor, documentId, ProjectRole.VIEWER);
        ExportJob job = findJob(documentId, jobId);
        if (job.status != ExportStatus.DONE || job.resultPdf == null) {
            throw new NotFoundException("PDF not ready for job: " + jobId);
        }
        return job.resultPdf;
    }

    private ExportJobDto doCreateJob(UUID documentId, String profile, Account actor) {
        Document doc = guard.require(actor, documentId, ProjectRole.EDITOR);

        ExportJob job = new ExportJob();
        job.document = doc;
        job.createdBy = actor;
        job.profile = profile;
        job.status = ExportStatus.PENDING;
        job.createdAt = Instant.now();
        job.persist();

        Map<String, Object> payload = new HashMap<>();
        payload.put("profile", profile);
        payload.put("jobId", job.id.toString());
        recordEvent(doc, null, EventType.EXPORT_REQUESTED, actor, payload);

        return ExportJobDto.from(job);
    }

    /**
     * Выполняет задание в отдельном потоке.
     */
    void runJob(UUID jobId) {
        try {
            QuarkusTransaction.requiringNew().run(() -> {
                ExportJob job = ExportJob.findById(jobId);
                if (job == null || job.status != ExportStatus.PENDING) {
                    return;
                }
                job.status = ExportStatus.RUNNING;
                job.startedAt = Instant.now();
            });

            ExportRenderer.RenderResult result = QuarkusTransaction
                    .requiringNew()
                    .call(() -> {
                        ExportJob job = ExportJob.findById(jobId);
                        if (job == null) {
                            throw new NotFoundException("ExportJob disappeared: " + jobId);
                        }
                        Document doc = job.document;
                        List<Chapter> chapters = Chapter.list(
                                "document.id = ?1 order by orderIndex", doc.id);
                        return renderer.render(doc, chapters, job.profile);
                    });

            QuarkusTransaction.requiringNew().run(() -> {
                ExportJob job = ExportJob.findById(jobId);
                if (job != null) {
                    job.resultPdf = result.pdf();
                    job.preflightReport = result.preflightReport();
                    job.templateVersion = TEMPLATE_VERSION;
                    job.status = ExportStatus.DONE;
                    job.finishedAt = Instant.now();
                    job.errorMessage = null;

                    Map<String, Object> payload = new HashMap<>();
                    payload.put("jobId", jobId.toString());
                    payload.put("pages", extractPages(result.preflightReport()));
                    payload.put("templateVersion", TEMPLATE_VERSION);
                    recordEvent(job.document, null, EventType.EXPORT_COMPLETED,
                            job.createdBy, payload);
                }
            });
        } catch (Exception e) {
            LOG.errorf(e, "Export job failed: %s", jobId);
            String message = truncate(e.getMessage(), MAX_ERROR_LENGTH);
            try {
                QuarkusTransaction.requiringNew().run(() -> {
                    ExportJob job = ExportJob.findById(jobId);
                    if (job != null) {
                        job.status = ExportStatus.FAILED;
                        job.errorMessage = message;
                        job.finishedAt = Instant.now();

                        Map<String, Object> payload = new HashMap<>();
                        payload.put("jobId", jobId.toString());
                        payload.put("error", message);
                        recordEvent(job.document, null, EventType.EXPORT_FAILED,
                                job.createdBy, payload);
                    }
                });
            } catch (Exception inner) {
                LOG.errorf(inner, "Failed to mark export job as FAILED: %s", jobId);
            }
        }
    }

    private ExportJob findJob(UUID documentId, UUID jobId) {
        ExportJob job = ExportJob.findById(jobId);
        if (job == null || !job.document.id.equals(documentId)) {
            throw new NotFoundException("Export job not found: " + jobId);
        }
        return job;
    }

    /**
     * Записывает событие аудита через {@link EventService#append}.
     *
     * @param doc       документ
     * @param versionId версия файла (для экспорта — {@code null})
     * @param type      тип события
     * @param actor     актор
     * @param payload   данные события
     */
    private void recordEvent(Document doc, UUID versionId, EventType type,
                             Account actor, Map<String, Object> payload) {
        eventService.append(
                doc.id,
                doc.project.id,
                versionId,
                type,
                actor,
                payload
        );
    }

    private static String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static int extractPages(tools.jackson.databind.JsonNode report) {
        if (report == null) {
            return 0;
        }
        tools.jackson.databind.JsonNode pages = report.get("pages");
        return pages == null ? 0 : pages.asInt(0);
    }
}