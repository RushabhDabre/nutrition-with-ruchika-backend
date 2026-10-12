package com.dietitian.models.contentmodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Table(name = "banners")
@Getter
@Setter
public class Banner {

    @Id
    @GeneratedValue
    private UUID id;

    /** The bold headline text shown in the strip, e.g. "New Year Offer - 20% Off!" */
    @Column(nullable = false)
    private String title;

    /** Short optional line shown next to the title on wider screens. */
    private String subtitle;

    /** Optional - a small icon/badge image (NOT a full banner graphic). Shown at ~36px. */
    private String imageUrl;

    private String linkUrl; // optional - where clicking the CTA button goes

    /** Label for the CTA button, e.g. "Book Now". Defaults to "Learn More" on the frontend if blank. */
    private String buttonText;

    /** If true, clicking this banner opens a direct checkout/enrollment modal for a special plan */
    @Column(nullable = false, columnDefinition = "boolean default false")
    private Boolean paymentRequired = false;

    /** Price in INR for this special festive offer / plan */
    private Integer priceInr;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BannerDisplayType displayType = BannerDisplayType.STRIP;

    private LocalDate startDate; // null = show immediately
    private LocalDate endDate;   // null = show indefinitely

    @Column(nullable = false)
    private Integer displayOrder = 0;

    @Column(nullable = false)
    private Boolean active = true;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
