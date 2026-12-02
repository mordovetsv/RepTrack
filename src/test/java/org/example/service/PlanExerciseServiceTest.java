package org.example.service;

import org.example.entity.Exercise;
import org.example.entity.PlanExercise;
import org.example.entity.TrainingPlan;
import org.example.entity.enums.DayOfWeek;
import org.example.repository.PlanExerciseRepository;
import org.example.validation.IdValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlanExerciseServiceTest {

    private static final long USER_ID = 1L;
    private static final long PLAN_ID = 3L;
    private static final long EXERCISE_ID = 5L;

    @Mock
    private PlanExerciseRepository repository;

    @Mock
    private TrainingPlanService trainingPlanService;

    @Mock
    private ExerciseService exerciseService;

    private PlanExerciseService service;

    @BeforeEach
    void setUp() {
        service = new PlanExerciseService(repository, trainingPlanService, exerciseService, new IdValidator());
    }

    private TrainingPlan plan() {
        TrainingPlan plan = new TrainingPlan();
        plan.setId(PLAN_ID);
        return plan;
    }

    private PlanExercise planExercise(DayOfWeek dayOfWeek) {
        return new PlanExercise(null, null, dayOfWeek, 3, 10);
    }

    private PlanExercise planExerciseOfPlan(long id) {
        PlanExercise planExercise = new PlanExercise(plan(), null, DayOfWeek.MONDAY, 3, 10);
        planExercise.setId(id);
        return planExercise;
    }

    private void givenOwnedPlanAndSelectableExercise() {
        when(trainingPlanService.getOwnedByUserAndId(USER_ID, PLAN_ID)).thenReturn(plan());
        when(exerciseService.getSelectableForUser(USER_ID, EXERCISE_ID)).thenReturn(new Exercise());
    }

    @Test
    void addExercise_throwsWhenDefaultTargetSetsIsNotPositive() {
        assertThatThrownBy(() -> service.addExercise(USER_ID, PLAN_ID, EXERCISE_ID, DayOfWeek.MONDAY, 0, 10))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addExercise_throwsWhenDefaultTargetRepsIsNull() {
        assertThatThrownBy(() -> service.addExercise(USER_ID, PLAN_ID, EXERCISE_ID, DayOfWeek.MONDAY, 3, null))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addExercise_storesDefaultScheme() {
        givenOwnedPlanAndSelectableExercise();
        when(repository.save(any(PlanExercise.class))).thenAnswer(i -> i.getArgument(0));

        PlanExercise result = service.addExercise(USER_ID, PLAN_ID, EXERCISE_ID, DayOfWeek.MONDAY, 3, 10);

        assertThat(result.getDayOfWeek()).isEqualTo(DayOfWeek.MONDAY);
        assertThat(result.getDefaultTargetSets()).isEqualTo(3);
        assertThat(result.getDefaultTargetReps()).isEqualTo(10);
    }

    @Test
    void addExercise_translatesDuplicateIntoIllegalState() {
        givenOwnedPlanAndSelectableExercise();
        when(repository.save(any(PlanExercise.class)))
                .thenThrow(new DataIntegrityViolationException("uq_plan_exercises_plan_exercise_day"));

        assertThatThrownBy(() -> service.addExercise(USER_ID, PLAN_ID, EXERCISE_ID, DayOfWeek.MONDAY, 3, 10))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void getExercisesForPlanGroupedByDay_groupsByDayInWeekOrder() {
        when(trainingPlanService.getSelectableForUser(USER_ID, PLAN_ID)).thenReturn(plan());
        when(repository.findByTrainingPlan_Id(PLAN_ID)).thenReturn(List.of(
                planExercise(DayOfWeek.FRIDAY),
                planExercise(DayOfWeek.MONDAY),
                planExercise(DayOfWeek.FRIDAY)));

        Map<DayOfWeek, List<PlanExercise>> result = service.getExercisesForPlanGroupedByDay(USER_ID, PLAN_ID);

        assertThat(result.keySet()).containsExactly(DayOfWeek.MONDAY, DayOfWeek.FRIDAY);
        assertThat(result.get(DayOfWeek.MONDAY)).hasSize(1);
        assertThat(result.get(DayOfWeek.FRIDAY)).hasSize(2);
    }

    @Test
    void getExercisesForPlanGroupedByDay_returnsEmptyMapForEmptyPlan() {
        when(trainingPlanService.getSelectableForUser(USER_ID, PLAN_ID)).thenReturn(plan());
        when(repository.findByTrainingPlan_Id(PLAN_ID)).thenReturn(List.of());

        assertThat(service.getExercisesForPlanGroupedByDay(USER_ID, PLAN_ID)).isEmpty();
    }

    @Test
    void getSelectableForUser_checksAccessToOwningPlan() {
        PlanExercise planExercise = planExerciseOfPlan(9L);
        when(repository.findById(9L)).thenReturn(Optional.of(planExercise));
        when(trainingPlanService.getSelectableForUser(USER_ID, PLAN_ID)).thenReturn(plan());

        PlanExercise result = service.getSelectableForUser(USER_ID, 9L);

        assertThat(result).isSameAs(planExercise);
        verify(trainingPlanService).getSelectableForUser(USER_ID, PLAN_ID);
    }

    @Test
    void getSelectableForUser_propagatesWhenPlanIsNotAvailable() {
        when(repository.findById(9L)).thenReturn(Optional.of(planExerciseOfPlan(9L)));
        when(trainingPlanService.getSelectableForUser(USER_ID, PLAN_ID))
                .thenThrow(new IllegalArgumentException("Training plan not found or not available for user"));

        assertThatThrownBy(() -> service.getSelectableForUser(USER_ID, 9L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getById_throwsWhenNotFound() {
        when(repository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(9L))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
