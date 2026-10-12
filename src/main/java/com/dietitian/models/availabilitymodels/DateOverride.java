package com.dietitian.models.availabilitymodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "date_override", uniqueConstraints = {@UniqueConstraint(columnNames = "date")})
public class DateOverride {

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private UUID id;

    @Column(nullable = false, unique = true)
    private LocalDate date;

    private boolean fullDayBlocked;

    @ElementCollection
    private Set<LocalTime> blockedSlots;

    private String reason;

    private LocalDateTime createdAt;
}
