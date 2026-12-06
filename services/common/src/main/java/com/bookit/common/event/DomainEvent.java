package com.bookit.common.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Common shape of every event published to Kafka.
 *
 * <p>{@code eventId} lets consumers skip duplicates (Kafka delivers at least once),
 * and {@code aggregateId} is used as the Kafka message key so all events for one
 * booking land on the same partition and stay in order.
 */
public interface DomainEvent {

    /** Unique ID of this event; stored by consumers in processed_events. */
    UUID eventId();

    /** ID of the thing the event is about, e.g. the bookingId. Used as the Kafka key. */
    UUID aggregateId();

    /** When the event happened (UTC). */
    Instant occurredAt();
}
