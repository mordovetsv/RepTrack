package org.example.service;

import org.example.dto.GoalContext;
import org.example.dto.PreviousGoal;
import org.example.dto.RecommendationContext;
import org.example.dto.SetHistory;
import org.example.entity.Exercise;
import org.example.entity.Goal;
import org.example.entity.PlanExercise;
import org.example.entity.User;
import org.example.entity.WorkoutSet;
import org.example.entity.enums.DayOfWeek;
import org.example.entity.enums.MuscleGroup;
import org.example.validation.IdValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link GoalService} и {@link WorkoutSetService} замоканы как границы; сам
 * сборщик проверяется целиком — как он раскладывает доменные объекты в DTO.
 * {@link WorkoutSet} мокается, потому что у него нет сеттера {@code createdAt},
 * а история фильтруется именно по нему.
 */
@ExtendWith(MockitoExtension.class)
class RecommendationContextBuilderTest {

    private static final long USER_ID = 1L;
    private static final long GOAL_ID = 100L;
    private static final long PLAN_EXERCISE_ID = 1000L;

    @Mock
    private GoalService goalService;

    @Mock
    private WorkoutSetService workoutSetService;

    private RecommendationContextBuilder builder;

    @BeforeEach
    void setUp() {
        builder = new RecommendationContextBuilder(goalService, workoutSetService, new IdValidator());
    }

    private Exercise exercise(String name, Set<MuscleGroup> muscleGroups) {
        Exercise exercise = new Exercise();
        exercise.setName(name);
        exercise.setMuscleGroups(muscleGroups);
        return exercise;
    }

    private PlanExercise planExercise(Exercise exercise) {
        PlanExercise planExercise = new PlanExercise(null, exercise, DayOfWeek.MONDAY, 5, 8);
        planExercise.setId(PLAN_EXERCISE_ID);
        return planExercise;
    }

    private Goal goal(PlanExercise planExercise, int targetSets, int targetReps, int weightGrams) {
        User owner = new User();
        owner.setId(USER_ID);
        Goal goal = new Goal(owner, planExercise, targetSets, targetReps, weightGrams);
        goal.setId(GOAL_ID);
        return goal;
    }

    private WorkoutSet set(OffsetDateTime createdAt, int setNumber, int repsDone, int weightGrams) {
        WorkoutSet set = mock(WorkoutSet.class);
        when(set.getCreatedAt()).thenReturn(createdAt);
        when(set.getSetNumber()).thenReturn(setNumber);
        when(set.getRepsDone()).thenReturn(repsDone);
        when(set.getWeightGrams()).thenReturn(weightGrams);
        return set;
    }

    /**
     * Полный кейс: по цели есть упражнение, группы мышц, целевые показатели,
     * предыдущая цель и история подходов — всё должно раскладываться в DTO.
     */
    @Test
    void build_returnsFullContextForGoalWithHistoryAndPreviousGoal() {
        Exercise exercise = exercise("Bench Press", Set.of(MuscleGroup.CHEST, MuscleGroup.ARMS));
        PlanExercise planExercise = planExercise(exercise);
        Goal goal = goal(planExercise, 5, 8, 60_000);
        Goal previous = goal(planExercise, 4, 10, 55_000);

        OffsetDateTime createdAt = OffsetDateTime.now().minusDays(1);
        WorkoutSet set = set(createdAt, 1, 10, 60_000);

        when(goalService.getCurrentGoalsForUser(USER_ID)).thenReturn(List.of(goal));
        when(goalService.getPreviousGoalForPlanExercise(USER_ID, PLAN_EXERCISE_ID))
                .thenReturn(Optional.of(previous));
        when(workoutSetService.getSetsForGoal(USER_ID, GOAL_ID)).thenReturn(List.of(set));

        RecommendationContext context = builder.build(USER_ID);

        assertThat(context.userId()).isEqualTo(USER_ID);
        assertThat(context.goals()).hasSize(1);

        GoalContext goalContext = context.goals().get(0);
        assertThat(goalContext.planExerciseId()).isEqualTo(PLAN_EXERCISE_ID);
        assertThat(goalContext.exerciseName()).isEqualTo("Bench Press");
        assertThat(goalContext.muscleGroups()).containsExactlyInAnyOrder(MuscleGroup.CHEST, MuscleGroup.ARMS);
        assertThat(goalContext.targetSets()).isEqualTo(5);
        assertThat(goalContext.targetReps()).isEqualTo(8);
        assertThat(goalContext.targetWeightGrams()).isEqualTo(60_000);
        assertThat(goalContext.previousGoal()).isEqualTo(new PreviousGoal(4, 10, 55_000));
        assertThat(goalContext.sets())
                .containsExactly(new SetHistory(createdAt.toLocalDate(), 1, 10, 60_000));
    }

    /** Нет целей — контекст пуст, история подходов не запрашивается. */
    @Test
    void build_returnsEmptyContextWhenThereAreNoGoals() {
        when(goalService.getCurrentGoalsForUser(USER_ID)).thenReturn(List.of());

        RecommendationContext context = builder.build(USER_ID);

        assertThat(context.userId()).isEqualTo(USER_ID);
        assertThat(context.goals()).isEmpty();
        verifyNoInteractions(workoutSetService);
    }

    /** Валидация id идёт до любых обращений наружу: {@code null} — и ничего не вызывается. */
    @Test
    void build_throwsWhenUserIdIsNull() {
        assertThatThrownBy(() -> builder.build(null))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(goalService);
        verifyNoInteractions(workoutSetService);
    }

    /**
     * Предыдущей цели по упражнению не было — поле {@code previousGoal} в DTO
     * заполняется {@code null}, а не отсутствует.
     */
    @Test
    void build_setsNullPreviousGoalWhenThereIsNoPreviousGoal() {
        Exercise exercise = exercise("Squat", Set.of(MuscleGroup.LEGS));
        PlanExercise planExercise = planExercise(exercise);
        Goal goal = goal(planExercise, 5, 8, 80_000);

        when(goalService.getCurrentGoalsForUser(USER_ID)).thenReturn(List.of(goal));
        when(goalService.getPreviousGoalForPlanExercise(USER_ID, PLAN_EXERCISE_ID))
                .thenReturn(Optional.empty());
        when(workoutSetService.getSetsForGoal(USER_ID, GOAL_ID)).thenReturn(List.of());

        RecommendationContext context = builder.build(USER_ID);

        assertThat(context.goals()).hasSize(1);
        assertThat(context.goals().get(0).previousGoal()).isNull();
        assertThat(context.goals().get(0).sets()).isEmpty();
    }
}
