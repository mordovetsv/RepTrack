package org.example.factory;

import org.example.entity.Goal;
import org.example.entity.PlanExercise;
import org.example.entity.User;
import org.springframework.stereotype.Component;


/**
 * Собирает новый объект {@link Goal}, валидируя значения его полей.
 * Не занимается персистентностью и не обращается к другим сервисам/репозиториям —
 * {@code userId} и {@code planExercise} должны быть уже резолвлены и провалидированы
 * вызывающим кодом.
 */
@Component
public class GoalFactory {

    /**
     * Создаёт новую (несохранённую) цель.
     *
     * @param userId       идентификатор пользователя-владельца (уже провалидированный)
     * @param planExercise упражнение внутри плана, по которому ставится цель (уже резолвленное)
     * @param targetSets   целевое количество подходов
     * @param targetReps   целевое количество повторений в подходе
     * @param weightGrams  целевой рабочий вес в граммах (может быть {@code 0} для упражнений
     *                     с собственным весом, но не может быть отрицательным)
     * @return собранный, но ещё не сохранённый объект {@link Goal}
     * @throws IllegalArgumentException если {@code planExercise} равен {@code null}, если
     *                                  {@code targetSets}/{@code targetReps} равны {@code null}
     *                                  либо не положительны, либо {@code weightGrams} равен
     *                                  {@code null} или отрицателен
     */
    public Goal create(Long userId, PlanExercise planExercise,
                        Integer targetSets, Integer targetReps, Integer weightGrams) {
        if (planExercise == null) {
            throw new IllegalArgumentException("Plan exercise cannot be null");
        }
        if (targetSets == null || targetSets <= 0) {
            throw new IllegalArgumentException("Target sets must be positive");
        }
        if (targetReps == null || targetReps <= 0) {
            throw new IllegalArgumentException("Target reps must be positive");
        }
        if (weightGrams == null || weightGrams < 0) {
            throw new IllegalArgumentException("Weight cannot be negative");
        }

        User owner = new User();
        owner.setId(userId);

        return new Goal(owner, planExercise, targetSets, targetReps, weightGrams);
    }
}
