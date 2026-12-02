package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.dto.GoalContext;
import org.example.dto.PreviousGoal;
import org.example.dto.RecommendationContext;
import org.example.dto.SetHistory;
import org.example.entity.Goal;
import org.example.entity.WorkoutSet;
import org.example.entity.enums.MuscleGroup;
import org.example.validation.IdValidator;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Собирает {@link RecommendationContext} из доменных данных: текущие цели
 * пользователя, их целевые показатели, предыдущие цели по тем же упражнениям и
 * история подходов за последние 90 дней. Результат не содержит сущностей JPA и
 * предназначен для передачи LLM-ассистенту.
 */
@Component
@RequiredArgsConstructor
public class RecommendationContextBuilder {

    /** Глубина истории подходов, попадающей в контекст, в днях. */
    private static final int HISTORY_DAYS = 90;

    /** Максимум подходов по одной цели, попадающих в контекст. */
    private static final int MAX_SETS_PER_GOAL = 30;

    private final GoalService goalService;
    private final WorkoutSetService workoutSetService;
    private final IdValidator idValidator;

    /**
     * Собирает контекст рекомендации для пользователя: по каждой текущей цели —
     * упражнение плана, целевые показатели, предыдущая цель и история подходов.
     *
     * @param userId идентификатор пользователя
     * @return контекст рекомендации
     * @throws IllegalArgumentException если {@code userId} равен {@code null} либо не положителен
     */
    @Transactional(readOnly = true)
    public RecommendationContext build(Long userId) {
        idValidator.requirePositive(userId);
        List<Goal> goals = goalService.getCurrentGoalsForUser(userId);
        List<GoalContext> goalContexts = goals.stream()
                .map(goal -> buildGoalContext(userId, goal))
                .toList();
        return new RecommendationContext(userId, goalContexts);
    }

    /**
     * Собирает контекст одной цели. Выполняется внутри транзакции {@link #build},
     * поэтому ленивые связи {@code planExercise}, {@code exercise} и
     * {@code muscleGroups} доступны.
     */
    private GoalContext buildGoalContext(Long userId, Goal goal) {
        Long planExerciseId = goal.getPlanExercise().getId();
        String exerciseName = goal.getPlanExercise().getExercise().getName();
        List<MuscleGroup> muscleGroups = List.copyOf(
                goal.getPlanExercise().getExercise().getMuscleGroups());
        List<SetHistory> sets = buildSetHistory(userId, goal.getId());
        PreviousGoal previousGoal = goalService
                .getPreviousGoalForPlanExercise(userId, planExerciseId)
                .map(g -> new PreviousGoal(g.getTargetSets(), g.getTargetReps(), g.getWeightGrams()))
                .orElse(null);
        return new GoalContext(planExerciseId, exerciseName, muscleGroups,
                goal.getTargetSets(), goal.getTargetReps(), goal.getWeightGrams(),
                previousGoal, sets);
    }

    /**
     * Отбирает историю подходов по цели: подходы за последние 90 дней, не более
     * 30 самых свежих, в хронологическом порядке (по возрастанию даты).
     */
    private List<SetHistory> buildSetHistory(Long userId, Long goalId) {
        OffsetDateTime cutoff = OffsetDateTime.now().minusDays(HISTORY_DAYS);
        List<WorkoutSet> sets = workoutSetService.getSetsForGoal(userId, goalId).stream()
                .filter(s -> s.getCreatedAt().isAfter(cutoff))
                .sorted(Comparator.comparing(WorkoutSet::getCreatedAt))
                .toList();
        if (sets.size() > MAX_SETS_PER_GOAL) {
            sets = sets.subList(sets.size() - MAX_SETS_PER_GOAL, sets.size());
        }
        return sets.stream()
                .map(s -> new SetHistory(s.getCreatedAt().toLocalDate(),
                        s.getSetNumber(), s.getRepsDone(), s.getWeightGrams()))
                .toList();
    }
}
