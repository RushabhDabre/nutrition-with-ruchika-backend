package com.dietitian.models.bookingmodels;

public enum BookingStatus {
    PENDING,    // order created, payment not yet completed/verified
    CONFIRMED,  // payment verified, meeting link sent
    CANCELLED
}
