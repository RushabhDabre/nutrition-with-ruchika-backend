package com.dietitian.dto;

import com.dietitian.models.consultationmodels.ConsultationPlanPayment;

import java.util.UUID;

public record PaymentLinkResponse(
        UUID paymentId,
        UUID bookingId,
        UUID planId,
        String planName,
        Integer amountInr,
        String paymentLinkId,
        String shortUrl,
        String status,
        boolean emailSent
) {
    public static PaymentLinkResponse from(ConsultationPlanPayment payment, boolean emailSent) {
        return new PaymentLinkResponse(
                payment.getId(),
                payment.getBookingId(),
                payment.getPlanId(),
                payment.getPlanNameSnapshot(),
                payment.getAmountInr(),
                payment.getRazorpayPaymentLinkId(),
                payment.getRazorpayShortUrl(),
                payment.getStatus().name(),
                emailSent
        );
    }
}
