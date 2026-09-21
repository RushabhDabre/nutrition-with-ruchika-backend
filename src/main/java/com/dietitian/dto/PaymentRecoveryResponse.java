package com.dietitian.dto;

public record PaymentRecoveryResponse(
        String status,
        String bookingDate,
        String slotStartTime,
        Integer amount
) {
}
