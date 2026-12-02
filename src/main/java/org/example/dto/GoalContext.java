package org.example.dto;

import org.example.entity.enums.MuscleGroup;

import java.util.List;

/**
 * Одна цель пользователя в составе контекста рекомендации: упражнение плана,
 * целевые показатели, предыдущая (неактивная) цель по тому же упражнению и
 * история выполненных подходов. Вес — в граммах.
 *
 * @param planExerciseId    идентификатор упражнения внутри плана
 * @param exerciseName      название упражнения
 * @param muscleGroups      группы мышц, которые задействует упражнение
 * @param targetSets        целевое количество подходов
 * @param targetReps        целевое количество повторений в подходе
 * @param targetWeightGrams целевой рабочий вес в граммах
 * @param previousGoal      предыдущая цель по этому упражнению, либо {@code null}, если её не было
 * @param sets              история выполненных подходов по цели в хронологическом порядке
 */
public record GoalContext(
        Long planExerciseId, String exerciseName, List<MuscleGroup> muscleGroups,
        Integer targetSets, Integer targetReps, Integer targetWeightGrams,
        PreviousGoal previousGoal, List<SetHistory> sets) {

    /**
     * Проверяет обязательность полей и допустимость целевых значений, копируя
     * списки в неизменяемые.
     *
     * @throws IllegalArgumentException если {@code planExerciseId}, {@code exerciseName},
     *                                  {@code muscleGroups}, {@code targetSets}, {@code targetReps},
     *                                  {@code targetWeightGrams} или {@code sets} равен {@code null};
     *                                  если {@code targetSets}/{@code targetReps} не положительны;
     *                                  если {@code targetWeightGrams} отрицателен
     */
    public GoalContext {
        if (planExerciseId == null) {
            // Без упражнения плана неясно, о какой цели речь
            throw new IllegalArgumentException("Plan exercise id cannot be null");
        }
        if (exerciseName == null) {
            // Название упражнения нужно для осмысленного контекста для LLM
            throw new IllegalArgumentException("Exercise name cannot be null");
        }
        if (muscleGroups == null) {
            // Список групп мышц может быть пустым, но обязан присутствовать
            throw new IllegalArgumentException("Muscle groups cannot be null");
        }
        if (targetSets == null || targetSets <= 0) {
            // Ноль подходов не имеет смысла в целевой схеме
            throw new IllegalArgumentException("Target sets must be positive");
        }
        if (targetReps == null || targetReps <= 0) {
            // Ноль повторений не имеет смысла в целевой схеме
            throw new IllegalArgumentException("Target reps must be positive");
        }
        if (targetWeightGrams == null || targetWeightGrams < 0) {
            // Отрицательный вес невозможен; 0 допустим для упражнений с собственным весом
            throw new IllegalArgumentException("Target weight cannot be negative");
        }
        if (sets == null) {
            // История подходов обязательна, даже если она пустая
            throw new IllegalArgumentException("Sets cannot be null");
        }
        // Копии защищают контекст от изменения исходных списков после создания
        muscleGroups = List.copyOf(muscleGroups);
        sets = List.copyOf(sets);
    }
}
