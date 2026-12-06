package com.bookit.common.event;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TopicsTest {

    @Test
    void topicNamesFollowEntityDotPastTenseConvention() {
        assertThat(new String[] {
                Topics.BOOKING_CREATED, Topics.BOOKING_CONFIRMED, Topics.BOOKING_CANCELLED,
                Topics.PAYMENT_COMPLETED, Topics.PAYMENT_FAILED})
            .allMatch(name -> name.matches("^(booking|payment)\\.[a-z]+$"));
    }
}
