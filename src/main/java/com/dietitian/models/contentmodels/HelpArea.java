package com.dietitian.models.contentmodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** One card in the "What I Help With" strip, e.g. icon "⚖️", name "Weight Management". */
@Entity
@Table(name = "help_areas")
@Getter
@Setter
public class HelpArea {

    @Id
    @GeneratedValue
    private UUID id;

    private String icon; // emoji, e.g. "⚖️"

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Integer displayOrder = 0;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
