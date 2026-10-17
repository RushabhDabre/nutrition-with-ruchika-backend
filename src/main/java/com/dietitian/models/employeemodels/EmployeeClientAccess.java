package com.dietitian.models.employeemodels;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(
    name = "employee_client_access",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_employee_booking", columnNames = {"employee_id", "booking_id"})
    },
    indexes = {
        @Index(name = "idx_eca_employee_id", columnList = "employee_id"),
        @Index(name = "idx_eca_booking_id", columnList = "booking_id")
    }
)
public class EmployeeClientAccess {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "employee_id", nullable = false)
    private UUID employeeId;

    @Column(name = "booking_id", nullable = false)
    private UUID bookingId;

    @Column(nullable = false, updatable = false)
    private LocalDateTime assignedAt;

    @PrePersist
    protected void onCreate() {
        this.assignedAt = LocalDateTime.now();
    }
}
