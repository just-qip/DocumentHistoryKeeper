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

import java.time.Instant;
import java.util.UUID;

/**
 * Ассет документа: обложка или иллюстрация.
 */
@Entity
@Table(schema = "docs", name = "assets")
public class Asset extends PanacheEntityBase {

    /** Первичный ключ. */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    public UUID id;

    /** Документ-владелец ассета. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "document_id", nullable = false)
    public Document document;

    /** Тип ассета: {@code cover} или {@code illustration}. */
    @Column(nullable = false, length = 32)
    public String kind;

    /** MIME-тип содержимого. */
    @Column(nullable = false, length = 64)
    public String mime;

    /** Сырые байты содержимого. */
    @Column(nullable = false, columnDefinition = "bytea")
    public byte[] bytes;

    /** SHA-256 хэш содержимого (32 байта). */
    @Column(nullable = false, columnDefinition = "bytea")
    public byte[] sha256;

    /** Ширина в пикселях. */
    @Column
    public Integer width;

    /** Высота в пикселях. */
    @Column
    public Integer height;

    /** Горизонтальное разрешение (dpi). */
    @Column(name = "dpi_x")
    public Integer dpiX;

    /** Вертикальное разрешение (dpi). */
    @Column(name = "dpi_y")
    public Integer dpiY;

    /** Момент загрузки ассета. */
    @Column(name = "created_at", nullable = false)
    public Instant createdAt;
}