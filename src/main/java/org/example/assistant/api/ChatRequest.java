package org.example.assistant.api;

import java.util.List;
import java.util.Objects;

/**
 * Запрос к LLM: список сообщений и необязательные параметры генерации.
 *
 * @param messages    сообщения диалога, непустой список без {@code null}
 * @param temperature температура генерации; {@code null} — дефолт ассистента
 * @param maxTokens   максимум токенов ответа; {@code null} — дефолт ассистента
 */
public record ChatRequest(List<ChatMessage> messages, Double temperature, Integer maxTokens) {

    /**
     * Проверяет сообщения и параметры генерации, копируя список в неизменяемый.
     *
     * @throws IllegalArgumentException если {@code messages} равен {@code null},
     *                                  пуст или содержит {@code null}; если
     *                                  {@code temperature} вне диапазона 0..2;
     *                                  если {@code maxTokens} не положителен
     */
    public ChatRequest {
        if (messages == null || messages.isEmpty()) {
            // Без сообщений вызывать LLM нечего
            throw new IllegalArgumentException("Messages cannot be empty");
        }
        if (messages.stream().anyMatch(Objects::isNull)) {
            // null-элемент сломает сборку промпта
            throw new IllegalArgumentException("Messages cannot contain null");
        }
        // Копия защищает запрос от изменения исходного списка после создания
        messages = List.copyOf(messages);
        if (temperature != null && (temperature < 0.0 || temperature > 2.0)) {
            // Диапазон temperature у LLM обычно 0..2
            throw new IllegalArgumentException("Temperature must be between 0 and 2");
        }
        if (maxTokens != null && maxTokens <= 0) {
            // Ноль токенов не имеет смысла
            throw new IllegalArgumentException("Max tokens must be positive");
        }
    }
}
