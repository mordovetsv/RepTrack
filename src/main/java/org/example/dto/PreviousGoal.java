package org.example.dto;

/**
 * Предыдущая (неактивная) цель пользователя по упражнению — целевые значения,
 * с которых пользователь пришёл к текущей цели. Вес — в граммах.
 *
 * @param targetSets целевое количество подходов
 * @param targetReps целевое количество повторений в подходе
 * @param weightGrams целевой рабочий вес в граммах
 */
public record PreviousGoal(Integer targetSets, Integer targetReps, Integer weightGrams) {

    /**
     * Проверяет допустимость целевых значений.
     *
     * @throws IllegalArgumentException если {@code targetSets}, {@code targetReps} или
     *                                  {@code weightGrams} равен {@code null}; если
     *                                  {@code targetSets}/{@code targetReps} не положительны;
     *                                  если {@code weightGrams} отрицателен
     */
    public PreviousGoal {
        if (targetSets == null || targetSets <= 0) {
            // Ноль подходов не имеет смысла в целевой схеме
            throw new IllegalArgumentException("Target sets must be positive");
        }
        if (targetReps == null || targetReps <= 0) {
            // Ноль повторений не имеет смысла в целевой схеме
            throw new IllegalArgumentException("Target reps must be positive");
        }
        if (weightGrams == null || weightGrams < 0) {
            // Отрицательный вес невозможен; 0 допустим для упражнений с собственным весом
            throw new IllegalArgumentException("Weight cannot be negative");
        }
    }
}
