package org.example.assistant.api;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatUsageTest {

    @Test
    void chatUsage_throwsWhenAnyValueIsNegative() {
        assertThatThrownBy(() -> new ChatUsage(-1, 0, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChatUsage(0, -1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChatUsage(0, 0, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
