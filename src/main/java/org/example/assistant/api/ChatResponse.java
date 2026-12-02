package org.example.assistant.api;

/**
 * Ответ LLM.
 *
 * @param content текст ответа
 * @param model   модель, сгенерировавшая ответ; может быть {@code null}
 * @param usage   расход токенов; может быть {@code null}
 */
public record ChatResponse(String content, String model, ChatUsage usage) {

    /**
     * Проверяет, что ответ не пуст.
     *
     * @throws IllegalArgumentException если {@code content} равен {@code null}
     *                                  или пуст
     */
    public ChatResponse {
        if (content == null || content.isBlank()) {
            // Пустой ответ бесполезен и не должен уходить в core
            throw new IllegalArgumentException("Content cannot be blank");
        }
    }
}
