package org.example.dto;

import java.util.List;

/**
 * Контекст рекомендации для LLM-ассистента: пользователь и его текущие цели
 * вместе с историей выполненных подходов и предыдущими целями по тем же
 * упражнениям. Не содержит сущностей JPA.
 *
 * @param userId идентификатор пользователя
 * @param goals  цели пользователя в составе контекста, без {@code null}-элементов
 */
public record RecommendationContext(Long userId, List<GoalContext> goals) {

    /**
     * Проверяет обязательность пользователя и списка целей, копируя список в
     * неизменяемый.
     *
     * @throws IllegalArgumentException если {@code userId} равен {@code null},
     *                                  либо {@code goals} равен {@code null}
     */
    public RecommendationContext {
        if (userId == null) {
            // Без пользователя рекомендацию строить некому
            throw new IllegalArgumentException("User id cannot be null");
        }
        if (goals == null) {
            // Пустой список целей допустим, но сам список обязан присутствовать
            throw new IllegalArgumentException("Goals cannot be null");
        }
        // Копия защищает контекст от изменения исходного списка после создания
        goals = List.copyOf(goals);
    }
}
