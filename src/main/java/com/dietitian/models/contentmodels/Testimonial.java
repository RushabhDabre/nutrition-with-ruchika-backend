package com.dietitian.models.contentmodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "testimonials")
@Getter
@Setter
public class Testimonial {

    @Id
    @GeneratedValue
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TestimonialType type;

    @Column(nullable = false)
    private String clientName;

    private String tag; // e.g. "Weight Management" - shown under the name

    @Column(length = 1000)
    private String textContent; // the testimonial itself for TEXT type; optional caption for PHOTO/VIDEO

    private String mediaUrl; // Supabase Storage public URL - used for PHOTO/VIDEO types

    private Integer rating; // 1-5 stars, optional

    @Column(nullable = false)
    private Integer displayOrder = 0;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
