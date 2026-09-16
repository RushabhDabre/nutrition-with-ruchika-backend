package com.dietitian.models.contentmodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Single-row table (id is always 1) holding the site's editable content
 * as a JSON blob. Deliberately NOT modeled as a fully normalized set of
 * tables/columns - the content shape (hero text, about text, contact
 * info) mirrors the original siteData.js structure closely, so the admin
 * form and the public site both just read/write this one JSON document.
 *
 * Stored as plain TEXT (not Postgres jsonb) to avoid needing a custom
 * Hibernate type/converter dependency - we never query *inside* the JSON
 * from SQL, only read/write the whole blob, so TEXT is simpler and just
 * as correct here.
 */
@Entity
@Table(name = "site_settings")
@Getter
@Setter
public class SiteSettings {

    @Id
    private Integer id = 1;

    @Lob
    @Column(columnDefinition = "TEXT", nullable = false)
    private String contentJson;

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
