package com.dietitian.models.contentmodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** One card in the "Areas I Specialize In" services grid. */
@Entity
@Table(name = "service_offerings")
@Getter
@Setter
public class ServiceOffering {

    @Id
    @GeneratedValue
    private UUID id;

    private String icon; // emoji, e.g. "⚖️"

    @Column(nullable = false)
    private String title;

    @Column(length = 500)
    private String text;

    /** Comma-separated, e.g. "Fat Loss, Muscle Gain" - kept as a plain
     *  string rather than a separate tags table since it's just short
     *  display labels with no independent behavior of their own. */
    private String tags;

    @Column(nullable = false)
    private Integer displayOrder = 0;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
