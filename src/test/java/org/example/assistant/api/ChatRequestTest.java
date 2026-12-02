package org.example.assistant.api;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ChatRequestTest {

    private static final ChatMessage MESSAGE = new ChatMessage(ChatRole.USER, "context");

    @Test
    void chatRequest_throwsWhenMessagesIsNull() {
        assertThatThrownBy(() -> new ChatRequest(null, 0.2, 400))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void chatRequest_throwsWhenMessagesIsEmpty() {
        assertThatThrownBy(() -> new ChatRequest(List.of(), 0.2, 400))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void chatRequest_throwsWhenMessagesContainsNull() {
        List<ChatMessage> messages = new ArrayList<>();
        messages.add(MESSAGE);
        messages.add(null);

        assertThatThrownBy(() -> new ChatRequest(messages, 0.2, 400))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void chatRequest_throwsWhenTemperatureOutOfRange() {
        assertThatThrownBy(() -> new ChatRequest(List.of(MESSAGE), -0.1, 400))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ChatRequest(List.of(MESSAGE), 2.1, 400))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void chatRequest_throwsWhenMaxTokensIsNotPositive() {
        assertThatThrownBy(() -> new ChatRequest(List.of(MESSAGE), 0.2, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Список сообщений копируется в неизменяемый: изменение исходного списка
     * после создания запроса не должно влиять на уже собранный промпт.
     */
    @Test
    void chatRequest_copiesMessagesAndAllowsNullGenerationParams() {
        List<ChatMessage> source = new ArrayList<>();
        source.add(MESSAGE);
        ChatRequest request = new ChatRequest(source, null, null);
        source.add(new ChatMessage(ChatRole.USER, "later"));

        assertThat(request.messages()).containsExactly(MESSAGE);
        assertThat(request.temperature()).isNull();
        assertThat(request.maxTokens()).isNull();
    }
}
