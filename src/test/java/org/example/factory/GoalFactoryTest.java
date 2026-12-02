package org.example.factory;

import org.example.entity.Goal;
import org.example.entity.PlanExercise;
import org.example.entity.enums.DayOfWeek;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GoalFactoryTest {

    private final GoalFactory factory = new GoalFactory();

    private PlanExercise planExercise() {
        PlanExercise planExercise = new PlanExercise(null, null, DayOfWeek.MONDAY, 3, 10);
        planExercise.setId(1L);
        return planExercise;
    }

    @Test
    void create_buildsGoalWithGivenTargets() {
        PlanExercise planExercise = planExercise();

        Goal goal = factory.create(7L, planExercise, 3, 10, 60_000);

        assertThat(goal.getUser().getId()).isEqualTo(7L);
        assertThat(goal.getPlanExercise()).isSameAs(planExercise);
        assertThat(goal.getTargetSets()).isEqualTo(3);
        assertThat(goal.getTargetReps()).isEqualTo(10);
        assertThat(goal.getWeightGrams()).isEqualTo(60_000);
        assertThat(goal.getAchievedAt()).isNull();
    }

    /** Упражнения с собственным весом — вес 0 допустим, отрицательный нет. */
    @Test
    void create_allowsZeroWeight() {
        Goal goal = factory.create(7L, planExercise(), 3, 10, 0);

        assertThat(goal.getWeightGrams()).isZero();
    }

    @Test
    void create_throwsOnNegativeWeight() {
        assertThatThrownBy(() -> factory.create(7L, planExercise(), 3, 10, -1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_throwsOnNullWeight() {
        assertThatThrownBy(() -> factory.create(7L, planExercise(), 3, 10, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_throwsOnNonPositiveTargetSets() {
        assertThatThrownBy(() -> factory.create(7L, planExercise(), 0, 10, 60_000))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_throwsOnNonPositiveTargetReps() {
        assertThatThrownBy(() -> factory.create(7L, planExercise(), 3, 0, 60_000))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void create_throwsOnNullPlanExercise() {
        assertThatThrownBy(() -> factory.create(7L, null, 3, 10, 60_000))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
