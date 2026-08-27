package com.dietitian.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class CreateOrderResponse {
    private String orderId;
    private long amount;      // in paise
    private String currency;
    private String keyId;     // Razorpay public key - safe to expose to frontend
}
