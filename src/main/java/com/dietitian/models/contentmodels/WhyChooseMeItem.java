package com.dietitian.models.contentmodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** One card in the "Why Choose Me" section. */
@Entity
@Table(name = "why_choose_me_items")
@Getter
@Setter
public class WhyChooseMeItem {

    @Id
    @GeneratedValue
    private UUID id;

    private String icon; // emoji, e.g. "🎯"

    @Column(nullable = false)
    private String title;

    @Column(length = 500)
    private String text;

    @Column(nullable = false)
    private Integer displayOrder = 0;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
