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
 * Неизменяемая версия главы (снимок).
 */
@Entity
@Table(
        schema = "docs",
        name = "chapter_versions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"chapter_id", "version"})
)
public class ChapterVersion extends PanacheEntityBase {

    /** Первичный ключ. */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;

    /** Глава, к которой относится версия. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "chapter_id", nullable = false)
    public Chapter chapter;

    /** Порядковый номер версии внутри главы (начиная с 1). */
    @Column(nullable = false)
    public int version;

    /** Содержимое главы на момент версии. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    public JsonNode content;

    /** SHA-256 хэш содержимого. */
    @Column(name = "content_hash", nullable = false, columnDefinition = "bytea")
    public byte[] contentHash;

    /** Автор снимка (может быть {@code null}). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "author_id")
    public Account author;

    /** Комментарий к версии. */
    @Column
    public String comment;

    /** Момент создания версии. */
    @Column(name = "created_at", nullable = false)
    public Instant createdAt;
}