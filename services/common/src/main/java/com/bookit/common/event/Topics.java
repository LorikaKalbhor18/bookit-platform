package com.bookit.common.event;

/**
 * Kafka topic names, in one place so producers and consumers can't drift apart.
 * Must match the topics created in infra/docker/docker-compose.yml (kafka-init).
 */
public final class Topics {

    public static final String BOOKING_CREATED = "booking.created";
    public static final String BOOKING_CONFIRMED = "booking.confirmed";
    public static final String BOOKING_CANCELLED = "booking.cancelled";
    public static final String PAYMENT_COMPLETED = "payment.completed";
    public static final String PAYMENT_FAILED = "payment.failed";

    private Topics() {
    }
}
