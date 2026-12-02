package org.example.service;

import org.example.entity.Goal;
import org.example.entity.PlanExercise;
import org.example.entity.User;
import org.example.entity.enums.DayOfWeek;
import org.example.factory.GoalFactory;
import org.example.repository.GoalRepository;
import org.example.validation.IdValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link GoalFactory} и {@link IdValidator} берутся настоящие: первый — чистый
 * сборщик с валидацией, покрытый своим тестом, второй — уже исчерпывающе
 * проверен в {@code IdValidatorTest}. Благодаря этому можно проверять объект,
 * уходящий в {@code repository.save}, и его поля. Моками закрыты только
 * репозиторий и соседний сервис.
 * <p>
 * Что сюда сознательно не входит: фильтр по текущему плану внутри нативных
 * запросов, срабатывание частичного уникального индекса и реальный эффект
 * {@code flush}. Репозиторий замокан, такие тесты были бы зелёными при любом
 * SQL — это зона интеграционных тестов.
 */
@ExtendWith(MockitoExtension.class)
class GoalServiceTest {

    private static final long USER_ID = 1L;
    private static final long GOAL_ID = 100L;
    private static final long PLAN_EXERCISE_ID = 1000L;

    @Mock
    private GoalRepository repository;

    @Mock
    private PlanExerciseService planExerciseService;

    private GoalService service;

    @BeforeEach
    void setUp() {
        service = new GoalService(repository, planExerciseService, new GoalFactory(), new IdValidator());
    }

    private PlanExercise planExercise(int targetSets, int targetReps) {
        PlanExercise planExercise = new PlanExercise(null, null, DayOfWeek.MONDAY, targetSets, targetReps);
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

    /**
     * Главный кейс метода: подходы и повторения новой цели берутся из дефолтной
     * схемы упражнения плана ({@code defaultTargetSets}/{@code defaultTargetReps}),
     * а вес — из аргумента, потому что в дефолтную схему он не входит.
     */
    @Test
    void createGoalFromPlanDefaults_takesSetsAndRepsFromPlanDefaultsAndWeightFromArgument() {
        PlanExercise planExercise = planExercise(5, 8);
        when(planExerciseService.getSelectableForUser(USER_ID, PLAN_EXERCISE_ID)).thenReturn(planExercise);
        when(repository.findByUser_IdAndPlanExercise_IdAndActiveTrue(USER_ID, PLAN_EXERCISE_ID))
                .thenReturn(Optional.empty());
        when(repository.save(any(Goal.class))).thenAnswer(i -> i.getArgument(0));

        Goal result = service.createGoalFromPlanDefaults(USER_ID, PLAN_EXERCISE_ID, 60_000);

        assertThat(result.getTargetSets()).isEqualTo(5);
        assertThat(result.getTargetReps()).isEqualTo(8);
        assertThat(result.getWeightGrams()).isEqualTo(60_000);
        assertThat(result.getPlanExercise()).isSameAs(planExercise);
        assertThat(result.isActive()).isTrue();
        assertThat(result.getAchievedAt()).isNull();
    }

    /**
     * Если по упражнению уже есть активная цель, вторую создавать нельзя:
     * {@code IllegalStateException}, сохранения нет. Иначе двойной тап на выборе
     * веса породил бы две активные цели.
     */
    @Test
    void createGoalFromPlanDefaults_throwsWhenActiveGoalExists() {
        PlanExercise planExercise = planExercise(5, 8);
        Goal activeGoal = goal(planExercise, 5, 8, 60_000);
        when(planExerciseService.getSelectableForUser(USER_ID, PLAN_EXERCISE_ID)).thenReturn(planExercise);
        when(repository.findByUser_IdAndPlanExercise_IdAndActiveTrue(USER_ID, PLAN_EXERCISE_ID))
                .thenReturn(Optional.of(activeGoal));

        assertThatThrownBy(() -> service.createGoalFromPlanDefaults(USER_ID, PLAN_EXERCISE_ID, 65_000))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    /**
     * Даже если активная цель уже выполнена ({@code achievedAt != null}), она
     * остаётся активной до замены — создавать новую нужно через
     * {@code updateGoal}, а не {@code createGoalFromPlanDefaults}.
     */
    @Test
    void createGoalFromPlanDefaults_throwsWhenActiveGoalIsAchieved() {
        PlanExercise planExercise = planExercise(5, 8);
        Goal achievedGoal = goal(planExercise, 5, 8, 60_000);
        achievedGoal.markAchieved();
        when(planExerciseService.getSelectableForUser(USER_ID, PLAN_EXERCISE_ID)).thenReturn(planExercise);
        when(repository.findByUser_IdAndPlanExercise_IdAndActiveTrue(USER_ID, PLAN_EXERCISE_ID))
                .thenReturn(Optional.of(achievedGoal));

        assertThatThrownBy(() -> service.createGoalFromPlanDefaults(USER_ID, PLAN_EXERCISE_ID, 65_000))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    /**
     * Упражнение из недоступного пользователю плана: исключение от
     * {@link PlanExerciseService#getSelectableForUser} пробрасывается, и
     * ничего не сохраняется. Проверка доступа обязана идти до вставки.
     */
    @Test
    void createGoalFromPlanDefaults_doesNotSaveWhenPlanExerciseIsNotAvailable() {
        when(planExerciseService.getSelectableForUser(USER_ID, PLAN_EXERCISE_ID))
                .thenThrow(new IllegalArgumentException("Plan exercise not available"));

        assertThatThrownBy(() -> service.createGoalFromPlanDefaults(USER_ID, PLAN_EXERCISE_ID, 60_000))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(repository);
    }

    /**
     * Гонка: проверку «активной цели нет» прошли два запроса разом, и вставку
     * отбил частичный уникальный индекс. Сервис обязан перевести
     * {@code DataIntegrityViolationException} в то же доменное исключение, что
     * и обычная проверка.
     */
    @Test
    void createGoalFromPlanDefaults_translatesConstraintViolationIntoIllegalState() {
        when(planExerciseService.getSelectableForUser(USER_ID, PLAN_EXERCISE_ID)).thenReturn(planExercise(5, 8));
        when(repository.findByUser_IdAndPlanExercise_IdAndActiveTrue(USER_ID, PLAN_EXERCISE_ID))
                .thenReturn(Optional.empty());
        when(repository.save(any(Goal.class)))
                .thenThrow(new DataIntegrityViolationException("uq_goals_user_plan_exercise_active"));

        assertThatThrownBy(() -> service.createGoalFromPlanDefaults(USER_ID, PLAN_EXERCISE_ID, 60_000))
                .isInstanceOf(IllegalStateException.class);
    }

    /**
     * Валидация id идёт до любых обращений наружу: невалидный {@code userId} —
     * и ни репозиторий, ни соседний сервис не трогаются.
     */
    @Test
    void createGoalFromPlanDefaults_throwsWhenUserIdIsNull() {
        assertThatThrownBy(() -> service.createGoalFromPlanDefaults(null, PLAN_EXERCISE_ID, 60_000))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(repository);
        verifyNoInteractions(planExerciseService);
    }

    /** Вес приходит снаружи, поэтому отрицательное значение должно отсекаться. */
    @Test
    void createGoalFromPlanDefaults_throwsOnNegativeWeight() {
        when(planExerciseService.getSelectableForUser(USER_ID, PLAN_EXERCISE_ID)).thenReturn(planExercise(5, 8));
        when(repository.findByUser_IdAndPlanExercise_IdAndActiveTrue(USER_ID, PLAN_EXERCISE_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createGoalFromPlanDefaults(USER_ID, PLAN_EXERCISE_ID, -1))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    /**
     * Happy path: старая цель деактивируется, новая создаётся активной по тому
     * же упражнению плана, подходы берутся из дефолтов плана, а повторения и
     * вес — из аргументов.
     */
    @Test
    void updateGoal_deactivatesOldGoalAndCreatesNewActiveOneTakingSetsFromPlan() {
        PlanExercise planExercise = planExercise(5, 8);
        Goal openGoal = goal(planExercise, 5, 8, 60_000);
        when(repository.findByUser_IdAndId(USER_ID, GOAL_ID)).thenReturn(Optional.of(openGoal));
        when(repository.saveAndFlush(any(Goal.class))).thenAnswer(i -> i.getArgument(0));
        when(planExerciseService.getSelectableForUser(USER_ID, PLAN_EXERCISE_ID)).thenReturn(planExercise);
        when(repository.save(any(Goal.class))).thenAnswer(i -> i.getArgument(0));

        Goal result = service.updateGoal(USER_ID, GOAL_ID, 8, 65_000);

        assertThat(openGoal.isActive()).isFalse();
        assertThat(result.isActive()).isTrue();
        assertThat(result.getTargetSets()).isEqualTo(5);
        assertThat(result.getTargetReps()).isEqualTo(8);
        assertThat(result.getWeightGrams()).isEqualTo(65_000);
        assertThat(result.getPlanExercise()).isSameAs(planExercise);
    }

    /**
     * Ключевой инвариант: {@code saveAndFlush} деактивированной цели должен
     * уйти в базу раньше {@code save} новой. С генерацией {@code IDENTITY}
     * вставка выполняется сразу, а обновление Hibernate иначе отложит до
     * flush, и уникальный индекс увидит две активные цели. Проверяется через
     * {@link InOrder}.
     */
    @Test
    void updateGoal_flushesDeactivatedGoalBeforeInsertingNewOne() {
        PlanExercise planExercise = planExercise(5, 8);
        Goal openGoal = goal(planExercise, 5, 8, 60_000);
        when(repository.findByUser_IdAndId(USER_ID, GOAL_ID)).thenReturn(Optional.of(openGoal));
        when(repository.saveAndFlush(any(Goal.class))).thenAnswer(i -> i.getArgument(0));
        when(planExerciseService.getSelectableForUser(USER_ID, PLAN_EXERCISE_ID)).thenReturn(planExercise);
        when(repository.save(any(Goal.class))).thenAnswer(i -> i.getArgument(0));

        service.updateGoal(USER_ID, GOAL_ID, 8, 65_000);

        InOrder order = inOrder(repository);
        order.verify(repository).saveAndFlush(openGoal);
        order.verify(repository).save(any(Goal.class));
    }

    /**
     * Цель не активна (уже заменена) — обновлять нечего:
     * {@code IllegalStateException}, новая цель не создаётся.
     */
    @Test
    void updateGoal_throwsWhenGoalIsNotActive() {
        Goal inactiveGoal = goal(planExercise(5, 8), 5, 8, 60_000);
        inactiveGoal.deactivate();
        when(repository.findByUser_IdAndId(USER_ID, GOAL_ID)).thenReturn(Optional.of(inactiveGoal));

        assertThatThrownBy(() -> service.updateGoal(USER_ID, GOAL_ID, 8, 65_000))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
        verify(repository, never()).saveAndFlush(any());
        verifyNoInteractions(planExerciseService);
    }

    /**
     * Цели нет или она чужая: {@code IllegalArgumentException} из проверки
     * владения, ничего не сохраняется.
     */
    @Test
    void updateGoal_throwsWhenGoalIsNotOwnedByUser() {
        when(repository.findByUser_IdAndId(USER_ID, GOAL_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateGoal(USER_ID, GOAL_ID, 8, 65_000))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
        verify(repository, never()).saveAndFlush(any());
    }

    /**
     * Доступ к плану перепроверяется и при обновлении, а не только при первом
     * создании цели.
     */
    @Test
    void updateGoal_checksPlanExerciseIsStillAvailable() {
        PlanExercise planExercise = planExercise(5, 8);
        Goal openGoal = goal(planExercise, 5, 8, 60_000);
        when(repository.findByUser_IdAndId(USER_ID, GOAL_ID)).thenReturn(Optional.of(openGoal));
        when(repository.saveAndFlush(any(Goal.class))).thenAnswer(i -> i.getArgument(0));
        when(planExerciseService.getSelectableForUser(USER_ID, PLAN_EXERCISE_ID))
                .thenThrow(new IllegalArgumentException("Training plan not found or not available for user"));

        assertThatThrownBy(() -> service.updateGoal(USER_ID, GOAL_ID, 8, 65_000))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    /** Гонка на вставке новой цели — так же, как при создании первой. */
    @Test
    void updateGoal_translatesConstraintViolationIntoIllegalState() {
        PlanExercise planExercise = planExercise(5, 8);
        Goal openGoal = goal(planExercise, 5, 8, 60_000);
        when(repository.findByUser_IdAndId(USER_ID, GOAL_ID)).thenReturn(Optional.of(openGoal));
        when(repository.saveAndFlush(any(Goal.class))).thenAnswer(i -> i.getArgument(0));
        when(planExerciseService.getSelectableForUser(USER_ID, PLAN_EXERCISE_ID)).thenReturn(planExercise);
        when(repository.save(any(Goal.class)))
                .thenThrow(new DataIntegrityViolationException("uq_goals_user_plan_exercise_active"));

        assertThatThrownBy(() -> service.updateGoal(USER_ID, GOAL_ID, 8, 65_000))
                .isInstanceOf(IllegalStateException.class);
    }

    /**
     * Документирующий кейс: при невалидных новых повторениях (например,
     * {@code targetReps = 0}) исключение прилетает уже после того, как старая
     * цель деактивирована и сброшена в базу. На практике всё откатится вместе
     * с транзакцией, но порядок стоит зафиксировать — и решить, устраивает ли он.
     */
    @Test
    void updateGoal_validatesNewRepsOnlyAfterDeactivatingOldGoal() {
        PlanExercise planExercise = planExercise(5, 8);
        Goal openGoal = goal(planExercise, 5, 8, 60_000);
        when(repository.findByUser_IdAndId(USER_ID, GOAL_ID)).thenReturn(Optional.of(openGoal));
        when(repository.saveAndFlush(any(Goal.class))).thenAnswer(i -> i.getArgument(0));
        when(planExerciseService.getSelectableForUser(USER_ID, PLAN_EXERCISE_ID)).thenReturn(planExercise);

        assertThatThrownBy(() -> service.updateGoal(USER_ID, GOAL_ID, 0, 65_000))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository).saveAndFlush(openGoal);
        verify(repository, never()).save(any());
    }

    /** Делегирование в репозиторий: что вернул, то и отдали. */
    @Test
    void getCurrentGoalForPlanExercise_returnsActiveGoalFromRepository() {
        Goal active = goal(planExercise(5, 8), 5, 8, 60_000);
        when(repository.findByUser_IdAndPlanExercise_IdAndActiveTrue(USER_ID, PLAN_EXERCISE_ID))
                .thenReturn(Optional.of(active));

        Optional<Goal> result = service.getCurrentGoalForPlanExercise(USER_ID, PLAN_EXERCISE_ID);

        assertThat(result).containsSame(active);
    }

    /** Активной цели по упражнению нет — пустой {@link Optional}. */
    @Test
    void getCurrentGoalForPlanExercise_returnsEmptyWhenThereIsNoActiveGoal() {
        when(repository.findByUser_IdAndPlanExercise_IdAndActiveTrue(USER_ID, PLAN_EXERCISE_ID))
                .thenReturn(Optional.empty());

        assertThat(service.getCurrentGoalForPlanExercise(USER_ID, PLAN_EXERCISE_ID)).isEmpty();
    }

    /**
     * Выполненная, но ещё не заменённая цель остаётся активной — метод вернёт
     * именно её. Решение о новой цели принимает вызывающий код по
     * {@code achievedAt}.
     */
    @Test
    void getCurrentGoalForPlanExercise_returnsAchievedGoalWhenItIsStillActive() {
        Goal achieved = goal(planExercise(5, 8), 5, 8, 60_000);
        achieved.markAchieved();
        when(repository.findByUser_IdAndPlanExercise_IdAndActiveTrue(USER_ID, PLAN_EXERCISE_ID))
                .thenReturn(Optional.of(achieved));

        Optional<Goal> result = service.getCurrentGoalForPlanExercise(USER_ID, PLAN_EXERCISE_ID);

        assertThat(result).containsSame(achieved);
        assertThat(result.get().getAchievedAt()).isNotNull();
    }

    /**
     * В репозиторий уходит числовой идентификатор дня, а не сам enum:
     * {@code FRIDAY} — это {@code 5}.
     */
    @Test
    void getCurrentGoalsForUserAndDay_passesNumericDayIdToRepository() {
        Goal current = goal(planExercise(5, 8), 5, 8, 60_000);
        when(repository.findCurrentGoalsForUserAndDay(USER_ID, (short) 5)).thenReturn(List.of(current));

        List<Goal> result = service.getCurrentGoalsForUserAndDay(USER_ID, DayOfWeek.FRIDAY);

        assertThat(result).containsExactly(current);
        verify(repository).findCurrentGoalsForUserAndDay(USER_ID, (short) 5);
    }

    /** День недели обязателен: {@code null} — и до репозитория дело не доходит. */
    @Test
    void getCurrentGoalsForUserAndDay_throwsWhenDayOfWeekIsNull() {
        assertThatThrownBy(() -> service.getCurrentGoalsForUserAndDay(USER_ID, null))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(repository);
    }

    /** Делегирование в репозиторий. */
    @Test
    void getCurrentGoalsForUser_returnsGoalsFromRepository() {
        Goal current = goal(planExercise(5, 8), 5, 8, 60_000);
        when(repository.findCurrentGoalsForUser(USER_ID)).thenReturn(List.of(current));

        List<Goal> result = service.getCurrentGoalsForUser(USER_ID);

        assertThat(result).containsExactly(current);
    }

    /** Цель найдена и принадлежит пользователю — возвращается как есть. */
    @Test
    void getOwnedByUserAndId_returnsFoundGoal() {
        Goal found = goal(planExercise(5, 8), 5, 8, 60_000);
        when(repository.findByUser_IdAndId(USER_ID, GOAL_ID)).thenReturn(Optional.of(found));

        Goal result = service.getOwnedByUserAndId(USER_ID, GOAL_ID);

        assertThat(result).isSameAs(found);
    }

    /**
     * Цель не найдена или принадлежит другому пользователю — для вызывающего
     * кода это одно и то же {@code IllegalArgumentException}.
     */
    @Test
    void getOwnedByUserAndId_throwsWhenGoalIsNotFound() {
        when(repository.findByUser_IdAndId(USER_ID, GOAL_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getOwnedByUserAndId(USER_ID, GOAL_ID))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /** Делегирование в репозиторий: что вернул, то и отдали. */
    @Test
    void getPreviousGoalForPlanExercise_returnsGoalFromRepository() {
        Goal previous = goal(planExercise(5, 8), 5, 8, 60_000);
        previous.deactivate();
        when(repository.findFirstByUser_IdAndPlanExercise_IdAndActiveFalseOrderByCreatedAtDesc(
                USER_ID, PLAN_EXERCISE_ID)).thenReturn(Optional.of(previous));

        Optional<Goal> result = service.getPreviousGoalForPlanExercise(USER_ID, PLAN_EXERCISE_ID);

        assertThat(result).containsSame(previous);
    }

    /** Предыдущей (неактивной) цели по упражнению ещё не было — пустой {@link Optional}. */
    @Test
    void getPreviousGoalForPlanExercise_returnsEmptyWhenThereIsNoPreviousGoal() {
        when(repository.findFirstByUser_IdAndPlanExercise_IdAndActiveFalseOrderByCreatedAtDesc(
                USER_ID, PLAN_EXERCISE_ID)).thenReturn(Optional.empty());

        assertThat(service.getPreviousGoalForPlanExercise(USER_ID, PLAN_EXERCISE_ID)).isEmpty();
    }
}
