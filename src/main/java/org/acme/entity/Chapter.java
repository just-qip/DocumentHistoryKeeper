package org.acme.entity;

import io.quarkus.hibernate.orm.panache.PanacheEntityBase;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.UUID;

/**
 * Текущая (draft) версия главы документа-книги.
 */
@Entity
@Table(
        schema = "docs",
        name = "chapters",
        uniqueConstraints = @UniqueConstraint(columnNames = {"document_id", "order_index"})
)
public class Chapter extends PanacheEntityBase {

    /** Первичный ключ. */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;

    /** Документ-владелец главы. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    public Document document;

    /** Порядковый номер главы в документе (начиная с 0). */
    @Column(name = "order_index", nullable = false)
    public int orderIndex;

    /** Заголовок главы. */
    @Column(length = 500)
    public String title;

    /** Содержимое главы: JSONB-массив блоков. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    public JsonNode content;

    /** SHA-256 канонического JSON содержимого. */
    @Column(name = "content_hash", nullable = false, columnDefinition = "bytea")
    public byte[] contentHash;

    /** Кто последним редактировал главу (может быть {@code null} для старых записей). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    public Account updatedBy;

    /** Момент создания главы. */
    @Column(name = "created_at", nullable = false)
    public Instant createdAt;

    /** Момент последнего изменения. */
    @Column(name = "updated_at", nullable = false)
    public Instant updatedAt;
}