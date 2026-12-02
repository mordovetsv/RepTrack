package org.example.assistant.api;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatMessageTest {

    @Test
    void chatMessage_throwsWhenRoleIsNull() {
        assertThatThrownBy(() -> new ChatMessage(null, "text"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void chatMessage_throwsWhenContentIsBlank() {
        assertThatThrownBy(() -> new ChatMessage(ChatRole.USER, "  "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void chatMessage_storesRoleAndContent() {
        ChatMessage message = new ChatMessage(ChatRole.SYSTEM, "be brief");

        assertThat(message.role()).isEqualTo(ChatRole.SYSTEM);
        assertThat(message.content()).isEqualTo("be brief");
    }
}
