package org.example.assistant.api;

/**
 * Расход токенов на вызов LLM. Любое поле может быть {@code null}, если
 * провайдер его не вернул.
 *
 * @param promptTokens     токены промпта
 * @param completionTokens токены ответа
 * @param totalTokens      всего токенов
 */
public record ChatUsage(Integer promptTokens, Integer completionTokens, Integer totalTokens) {

    /**
     * Проверяет, что расход токенов не отрицателен.
     *
     * @throws IllegalArgumentException если какое-либо значение отрицательно
     */
    public ChatUsage {
        requireNonNegative(promptTokens, "promptTokens");
        requireNonNegative(completionTokens, "completionTokens");
        requireNonNegative(totalTokens, "totalTokens");
    }

    private static void requireNonNegative(Integer value, String name) {
        if (value != null && value < 0) {
            // Отрицательный расход токенов — явная ошибка провайдера
            throw new IllegalArgumentException(name + " cannot be negative");
        }
    }
}
