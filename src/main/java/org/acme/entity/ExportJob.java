package org.acme.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.acme.enums.ExportStatus;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * Задание на экспорт документа в типографский формат.
 */
@Entity
@Table(schema = "docs", name = "export_jobs")
public class ExportJob extends PanacheEntityBase {

    /** Первичный ключ. */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;

    /** Документ, который экспортируется. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    public Document document;

    /** Кто запустил экспорт. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "created_by", nullable = false)
    public Account createdBy;

    /** Профиль печати: {@code a5-paperback}, {@code book-60x90} и т.п. */
    @Column(nullable = false, length = 64)
    public String profile;

    /** Текущий статус задания. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    public ExportStatus status;

    /** Готовый PDF; {@code null} до завершения. */
    @Column(name = "result_pdf", columnDefinition = "bytea")
    public byte[] resultPdf;

    /** Отчёт preflight; {@code null} до завершения. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "preflight_report", columnDefinition = "jsonb")
    public JsonNode preflightReport;

    /** Версия шаблона, которой собран PDF (для воспроизводимости). */
    @Column(name = "template_version", length = 64)
    public String templateVersion;

    /** Снимок ссылок на версии глав, из которых собран PDF. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "content_snapshot", columnDefinition = "jsonb")
    public JsonNode contentSnapshot;

    /** Текст ошибки, если задание завершилось неудачей. */
    @Column(name = "error_message")
    public String errorMessage;

    /** Момент создания задания. */
    @Column(name = "created_at", nullable = false)
    public Instant createdAt;

    /** Момент фактического старта рендера. */
    @Column(name = "started_at")
    public Instant startedAt;

    /** Момент завершения рендера (успех или ошибка). */
    @Column(name = "finished_at")
    public Instant finishedAt;
}