package org.example.assistant.api;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatResponseTest {

    @Test
    void chatResponse_throwsWhenContentIsBlank() {
        assertThatThrownBy(() -> new ChatResponse("  ", "model", null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
