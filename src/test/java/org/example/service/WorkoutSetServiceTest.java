package org.example.service;

import org.example.entity.Goal;
import org.example.entity.PlanExercise;
import org.example.entity.WorkoutSession;
import org.example.entity.WorkoutSet;
import org.example.entity.enums.DayOfWeek;
import org.example.repository.WorkoutSetRepository;
import org.example.validation.IdValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Проверяются ветвления самого сервиса. Содержимое запросов репозитория здесь
 * замокано, поэтому условия внутри SQL (например, что
 * {@code findInProgressGoalIds} игнорирует закрытые цели) юнит-тестами не
 * проверяются — это зона интеграционных тестов.
 */
@ExtendWith(MockitoExtension.class)
class WorkoutSetServiceTest {

    private static final long USER_ID = 1L;
    private static final long SESSION_ID = 10L;
    private static final long GOAL_ID = 100L;
    private static final long PLAN_EXERCISE_ID = 1000L;

    @Mock
    private WorkoutSetRepository repository;

    @Mock
    private WorkoutSessionService sessionService;

    @Mock
    private GoalService goalService;

    private WorkoutSetService service;

    @BeforeEach
    void setUp() {
        service = new WorkoutSetService(repository, sessionService, goalService, new IdValidator());
    }

    private WorkoutSession session(DayOfWeek dayOfWeek) {
        WorkoutSession session = new WorkoutSession();
        session.setId(SESSION_ID);
        session.setDayOfWeek(dayOfWeek);
        return session;
    }

    private Goal goal(DayOfWeek dayOfWeek, int targetSets, int targetReps) {
        PlanExercise planExercise = new PlanExercise(null, null, dayOfWeek, targetSets, targetReps);
        planExercise.setId(PLAN_EXERCISE_ID);

        Goal goal = new Goal(null, planExercise, targetSets, targetReps, 60_000);
        goal.setId(GOAL_ID);
        return goal;
    }

    private WorkoutSet set(WorkoutSession session, Goal goal, int setNumber, int repsDone) {
        WorkoutSet set = new WorkoutSet(session, goal, setNumber, repsDone, goal.getWeightGrams());
        set.setId(5L);
        return set;
    }

    private void givenOpenSessionAndGoal(WorkoutSession session, Goal goal) {
        when(sessionService.getOwnedByUserAndId(USER_ID, SESSION_ID)).thenReturn(session);
        when(goalService.getOwnedByUserAndId(USER_ID, GOAL_ID)).thenReturn(goal);
    }

    @Test
    void addSet_throwsWhenRepsDoneIsNegative() {
        assertThatThrownBy(() -> service.addSet(USER_ID, SESSION_ID, GOAL_ID, -1))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addSet_throwsWhenSessionIsFinished() {
        WorkoutSession session = session(DayOfWeek.MONDAY);
        session.setFinishedAt(OffsetDateTime.now());
        when(sessionService.getOwnedByUserAndId(USER_ID, SESSION_ID)).thenReturn(session);

        assertThatThrownBy(() -> service.addSet(USER_ID, SESSION_ID, GOAL_ID, 10))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addSet_throwsWhenGoalIsNotActive() {
        Goal goal = goal(DayOfWeek.MONDAY, 3, 10);
        goal.deactivate();
        givenOpenSessionAndGoal(session(DayOfWeek.MONDAY), goal);

        assertThatThrownBy(() -> service.addSet(USER_ID, SESSION_ID, GOAL_ID, 10))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addSet_throwsWhenGoalBelongsToAnotherSplitDay() {
        givenOpenSessionAndGoal(session(DayOfWeek.MONDAY), goal(DayOfWeek.FRIDAY, 3, 10));

        assertThatThrownBy(() -> service.addSet(USER_ID, SESSION_ID, GOAL_ID, 10))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addSet_throwsWhenExerciseAlreadyCompletedInSessionUnderAnotherGoal() {
        givenOpenSessionAndGoal(session(DayOfWeek.MONDAY), goal(DayOfWeek.MONDAY, 3, 10));
        when(repository.findCompletedGoalIdsInSession(SESSION_ID, PLAN_EXERCISE_ID))
                .thenReturn(List.of(GOAL_ID - 1));

        assertThatThrownBy(() -> service.addSet(USER_ID, SESSION_ID, GOAL_ID, 10))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addSet_throwsWhenAnotherGoalIsInProgress() {
        givenOpenSessionAndGoal(session(DayOfWeek.MONDAY), goal(DayOfWeek.MONDAY, 3, 10));
        when(repository.findCompletedGoalIdsInSession(SESSION_ID, PLAN_EXERCISE_ID)).thenReturn(List.of());
        when(repository.findInProgressGoalIds(SESSION_ID, GOAL_ID)).thenReturn(List.of(GOAL_ID + 1));

        assertThatThrownBy(() -> service.addSet(USER_ID, SESSION_ID, GOAL_ID, 10))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addSet_throwsWhenTargetSetsAlreadyLogged() {
        givenOpenSessionAndGoal(session(DayOfWeek.MONDAY), goal(DayOfWeek.MONDAY, 3, 10));
        when(repository.findCompletedGoalIdsInSession(SESSION_ID, PLAN_EXERCISE_ID)).thenReturn(List.of());
        when(repository.findInProgressGoalIds(SESSION_ID, GOAL_ID)).thenReturn(List.of());
        when(repository.findMaxSetNumber(SESSION_ID, GOAL_ID)).thenReturn(3);

        assertThatThrownBy(() -> service.addSet(USER_ID, SESSION_ID, GOAL_ID, 10))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addSet_logsNextSetNumberWithWeightTakenFromGoal() {
        WorkoutSession session = session(DayOfWeek.MONDAY);
        Goal goal = goal(DayOfWeek.MONDAY, 3, 10);
        givenOpenSessionAndGoal(session, goal);
        when(repository.findCompletedGoalIdsInSession(SESSION_ID, PLAN_EXERCISE_ID)).thenReturn(List.of());
        when(repository.findInProgressGoalIds(SESSION_ID, GOAL_ID)).thenReturn(List.of());
        when(repository.findMaxSetNumber(SESSION_ID, GOAL_ID)).thenReturn(1);
        when(repository.save(any(WorkoutSet.class))).thenAnswer(i -> i.getArgument(0));

        WorkoutSet result = service.addSet(USER_ID, SESSION_ID, GOAL_ID, 8);

        assertThat(result.getSetNumber()).isEqualTo(2);
        assertThat(result.getRepsDone()).isEqualTo(8);
        assertThat(result.getWeightGrams()).isEqualTo(goal.getWeightGrams());
        assertThat(result.getSession()).isSameAs(session);
        assertThat(result.getGoal()).isSameAs(goal);
    }

    @Test
    void updateSet_throwsWhenSessionIsFinished() {
        WorkoutSession session = session(DayOfWeek.MONDAY);
        session.setFinishedAt(OffsetDateTime.now());
        WorkoutSet set = set(session, goal(DayOfWeek.MONDAY, 3, 10), 1, 10);
        when(repository.findByIdAndSessionForUser(5L, SESSION_ID, USER_ID)).thenReturn(Optional.of(set));

        assertThatThrownBy(() -> service.updateSet(USER_ID, SESSION_ID, 5L, 9))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void updateSet_throwsWhenNextSetForSameGoalIsAlreadyLogged() {
        WorkoutSet set = set(session(DayOfWeek.MONDAY), goal(DayOfWeek.MONDAY, 3, 10), 1, 10);
        when(repository.findByIdAndSessionForUser(5L, SESSION_ID, USER_ID)).thenReturn(Optional.of(set));
        when(repository.existsBySession_IdAndGoal_IdAndSetNumberGreaterThan(SESSION_ID, GOAL_ID, 1))
                .thenReturn(true);

        assertThatThrownBy(() -> service.updateSet(USER_ID, SESSION_ID, 5L, 9))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void updateSet_throwsWhenSetNotFound() {
        when(repository.findByIdAndSessionForUser(5L, SESSION_ID, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateSet(USER_ID, SESSION_ID, 5L, 9))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void updateSet_changesRepsDone() {
        WorkoutSet set = set(session(DayOfWeek.MONDAY), goal(DayOfWeek.MONDAY, 3, 10), 1, 10);
        when(repository.findByIdAndSessionForUser(5L, SESSION_ID, USER_ID)).thenReturn(Optional.of(set));
        when(repository.existsBySession_IdAndGoal_IdAndSetNumberGreaterThan(SESSION_ID, GOAL_ID, 1))
                .thenReturn(false);
        when(repository.save(any(WorkoutSet.class))).thenAnswer(i -> i.getArgument(0));

        WorkoutSet result = service.updateSet(USER_ID, SESSION_ID, 5L, 9);

        assertThat(result.getRepsDone()).isEqualTo(9);
    }

    @Test
    void completeGoalInSession_fillsMissingSetsWithZeroReps() {
        Goal goal = goal(DayOfWeek.MONDAY, 3, 10);
        givenOpenSessionAndGoal(session(DayOfWeek.MONDAY), goal);
        when(repository.findCompletedGoalIdsInSession(SESSION_ID, PLAN_EXERCISE_ID)).thenReturn(List.of());
        when(repository.findMaxSetNumber(SESSION_ID, GOAL_ID)).thenReturn(1);

        service.completeGoalInSession(USER_ID, SESSION_ID, GOAL_ID);

        ArgumentCaptor<WorkoutSet> captor = ArgumentCaptor.forClass(WorkoutSet.class);
        verify(repository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues())
                .extracting(WorkoutSet::getSetNumber, WorkoutSet::getRepsDone, WorkoutSet::getWeightGrams)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(2, 0, goal.getWeightGrams()),
                        org.assertj.core.groups.Tuple.tuple(3, 0, goal.getWeightGrams()));
    }

    @Test
    void completeGoalInSession_doesNothingWhenAllSetsAreAlreadyLogged() {
        givenOpenSessionAndGoal(session(DayOfWeek.MONDAY), goal(DayOfWeek.MONDAY, 3, 10));
        when(repository.findCompletedGoalIdsInSession(SESSION_ID, PLAN_EXERCISE_ID)).thenReturn(List.of(GOAL_ID));
        when(repository.findMaxSetNumber(SESSION_ID, GOAL_ID)).thenReturn(3);

        service.completeGoalInSession(USER_ID, SESSION_ID, GOAL_ID);

        verify(repository, never()).save(any());
    }

    @Test
    void completeGoalInSession_throwsWhenExerciseAlreadyCompletedUnderAnotherGoal() {
        givenOpenSessionAndGoal(session(DayOfWeek.MONDAY), goal(DayOfWeek.MONDAY, 3, 10));
        when(repository.findCompletedGoalIdsInSession(SESSION_ID, PLAN_EXERCISE_ID))
                .thenReturn(List.of(GOAL_ID - 1));

        assertThatThrownBy(() -> service.completeGoalInSession(USER_ID, SESSION_ID, GOAL_ID))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void completeGoalInSession_throwsWhenGoalBelongsToAnotherSplitDay() {
        givenOpenSessionAndGoal(session(DayOfWeek.MONDAY), goal(DayOfWeek.FRIDAY, 3, 10));

        assertThatThrownBy(() -> service.completeGoalInSession(USER_ID, SESSION_ID, GOAL_ID))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void completeGoalInSession_throwsWhenGoalIsNotActive() {
        Goal inactiveGoal = goal(DayOfWeek.MONDAY, 3, 10);
        inactiveGoal.deactivate();
        givenOpenSessionAndGoal(session(DayOfWeek.MONDAY), inactiveGoal);

        assertThatThrownBy(() -> service.completeGoalInSession(USER_ID, SESSION_ID, GOAL_ID))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void getGoalForSession_returnsGoalCompletedInThisSession() {
        Goal completed = goal(DayOfWeek.MONDAY, 3, 10);
        when(sessionService.getOwnedByUserAndId(USER_ID, SESSION_ID)).thenReturn(session(DayOfWeek.MONDAY));
        when(repository.findCompletedGoalIdsInSession(SESSION_ID, PLAN_EXERCISE_ID)).thenReturn(List.of(GOAL_ID));
        when(goalService.getOwnedByUserAndId(USER_ID, GOAL_ID)).thenReturn(completed);

        Optional<Goal> result = service.getGoalForSession(USER_ID, SESSION_ID, PLAN_EXERCISE_ID);

        assertThat(result).containsSame(completed);
        verify(goalService, never()).getCurrentGoalForPlanExercise(anyLong(), anyLong());
    }

    @Test
    void getGoalForSession_fallsBackToCurrentGoal() {
        Goal current = goal(DayOfWeek.MONDAY, 3, 10);
        when(sessionService.getOwnedByUserAndId(USER_ID, SESSION_ID)).thenReturn(session(DayOfWeek.MONDAY));
        when(repository.findCompletedGoalIdsInSession(SESSION_ID, PLAN_EXERCISE_ID)).thenReturn(List.of());
        when(goalService.getCurrentGoalForPlanExercise(USER_ID, PLAN_EXERCISE_ID))
                .thenReturn(Optional.of(current));

        Optional<Goal> result = service.getGoalForSession(USER_ID, SESSION_ID, PLAN_EXERCISE_ID);

        assertThat(result).containsSame(current);
    }

    /**
     * Проверка владения идёт перед выборкой: после успешной проверки метод
     * возвращает подходы, которые отдал репозиторий.
     */
    @Test
    void getSetsForGoal_returnsSetsFromRepositoryAfterOwnershipCheck() {
        Goal goal = goal(DayOfWeek.MONDAY, 3, 10);
        when(goalService.getOwnedByUserAndId(USER_ID, GOAL_ID)).thenReturn(goal);
        List<WorkoutSet> sets = List.of(set(session(DayOfWeek.MONDAY), goal, 1, 10));
        when(repository.findByGoal_IdOrderByCreatedAtAsc(GOAL_ID)).thenReturn(sets);

        List<WorkoutSet> result = service.getSetsForGoal(USER_ID, GOAL_ID);

        assertThat(result).isSameAs(sets);
        verify(goalService).getOwnedByUserAndId(USER_ID, GOAL_ID);
    }

    /**
     * Если цель не принадлежит пользователю, исключение из проверки владения
     * пробрасывается, и репозиторий не трогается вовсе.
     */
    @Test
    void getSetsForGoal_throwsAndDoesNotTouchRepositoryWhenGoalIsNotOwned() {
        when(goalService.getOwnedByUserAndId(USER_ID, GOAL_ID))
                .thenThrow(new IllegalArgumentException("Goal not found"));

        assertThatThrownBy(() -> service.getSetsForGoal(USER_ID, GOAL_ID))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).findByGoal_IdOrderByCreatedAtAsc(anyLong());
    }

    @Test
    void isGoalAchieved_falseWhenNoSetsLoggedYet() {
        when(goalService.getOwnedByUserAndId(USER_ID, GOAL_ID)).thenReturn(goal(DayOfWeek.MONDAY, 3, 10));
        when(repository.findFirstByGoal_IdOrderByCreatedAtDesc(GOAL_ID)).thenReturn(Optional.empty());

        assertThat(service.isGoalAchieved(USER_ID, GOAL_ID)).isFalse();
    }

    @Test
    void isGoalAchieved_falseWhenFewerSetsThanTarget() {
        givenLastSetInSession();
        when(goalService.getOwnedByUserAndId(USER_ID, GOAL_ID)).thenReturn(goal(DayOfWeek.MONDAY, 3, 10));
        when(repository.findMaxSetNumber(SESSION_ID, GOAL_ID)).thenReturn(2);

        assertThat(service.isGoalAchieved(USER_ID, GOAL_ID)).isFalse();
    }

    @Test
    void isGoalAchieved_falseWhenSomeSetMissedTargetReps() {
        givenLastSetInSession();
        when(goalService.getOwnedByUserAndId(USER_ID, GOAL_ID)).thenReturn(goal(DayOfWeek.MONDAY, 3, 10));
        when(repository.findMaxSetNumber(SESSION_ID, GOAL_ID)).thenReturn(3);
        when(repository.countMeetingTarget(SESSION_ID, GOAL_ID, 10)).thenReturn(2L);

        assertThat(service.isGoalAchieved(USER_ID, GOAL_ID)).isFalse();
    }

    @Test
    void isGoalAchieved_trueWhenAllSetsMetTargetRepsInLastSession() {
        givenLastSetInSession();
        when(goalService.getOwnedByUserAndId(USER_ID, GOAL_ID)).thenReturn(goal(DayOfWeek.MONDAY, 3, 10));
        when(repository.findMaxSetNumber(SESSION_ID, GOAL_ID)).thenReturn(3);
        when(repository.countMeetingTarget(SESSION_ID, GOAL_ID, 10)).thenReturn(3L);

        assertThat(service.isGoalAchieved(USER_ID, GOAL_ID)).isTrue();
    }

    private void givenLastSetInSession() {
        WorkoutSet lastSet = set(session(DayOfWeek.MONDAY), goal(DayOfWeek.MONDAY, 3, 10), 1, 10);
        when(repository.findFirstByGoal_IdOrderByCreatedAtDesc(GOAL_ID)).thenReturn(Optional.of(lastSet));
    }
}
