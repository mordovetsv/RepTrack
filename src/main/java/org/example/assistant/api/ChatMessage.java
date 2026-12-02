package org.example.assistant.api;

/**
 * Одно сообщение диалога: роль и текст.
 *
 * @param role    роль сообщения
 * @param content текст сообщения
 */
public record ChatMessage(ChatRole role, String content) {

    /**
     * Проверяет обязательность роли и непустой текст сообщения.
     *
     * @throws IllegalArgumentException если {@code role} равен {@code null} или
     *                                  {@code content} равен {@code null} либо пуст
     */
    public ChatMessage {
        if (role == null) {
            // Роль обязательна: без неё нельзя построить сообщение для LLM
            throw new IllegalArgumentException("Role cannot be null");
        }
        if (content == null || content.isBlank()) {
            // Пустое сообщение бессмысленно и ломает формат промпта
            throw new IllegalArgumentException("Content cannot be blank");
        }
    }
}
