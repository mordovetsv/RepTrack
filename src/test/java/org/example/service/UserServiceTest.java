package org.example.service;

import org.example.entity.TrainingPlan;
import org.example.entity.User;
import org.example.entity.WorkoutSession;
import org.example.repository.UserRepository;
import org.example.validation.IdValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Все ветки {@link IdValidator#requirePositive} (null/0/отрицательное) уже
 * исчерпывающе проверены в {@code IdValidatorTest}. Здесь "throws"-тесты
 * используют единственный представительный невалидный кейс ({@code null})
 * — их цель не перепроверить правило валидации, а убедиться, что сервис
 * реально вызывает валидатор до похода в репозиторий.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository repository;

    @Mock
    private PlanExerciseService planExerciseService;

    @Mock
    private TrainingPlanService trainingPlanService;

    @Mock
    private WorkoutSessionService sessionService;

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(repository, planExerciseService, trainingPlanService,
                sessionService, new IdValidator());
    }

    @Test
    void findOrCreateByTelegramId_throwsWhenTelegramIdIsNull() {
        assertThatThrownBy(() -> userService.findOrCreateByTelegramId(null, "vic"))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(repository);
    }

    @Test
    void findOrCreateByTelegramId_returnsExistingUserWithoutSaving() {
        User existing = new User(42L, "vic");
        when(repository.findByTelegramId(42L)).thenReturn(Optional.of(existing));

        User result = userService.findOrCreateByTelegramId(42L, "vic");

        assertThat(result).isSameAs(existing);
        verify(repository, never()).save(any());
    }

    @Test
    void findOrCreateByTelegramId_createsNewUserWithGivenUsername() {
        when(repository.findByTelegramId(42L)).thenReturn(Optional.empty());
        when(repository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User result = userService.findOrCreateByTelegramId(42L, "vic");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(repository).save(captor.capture());
        User saved = captor.getValue();

        assertThat(saved.getTelegramId()).isEqualTo(42L);
        assertThat(saved.getUsername()).isEqualTo("vic");
        assertThat(result).isSameAs(saved);
    }

    @Test
    void findOrCreateByTelegramId_createsNewUserWithDefaultUsernameWhenNull() {
        when(repository.findByTelegramId(42L)).thenReturn(Optional.empty());
        when(repository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        userService.findOrCreateByTelegramId(42L, null);

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(repository).save(captor.capture());

        assertThat(captor.getValue().getUsername()).isEqualTo("Анонимный пользователь");
    }

    @Test
    void getByTelegramId_throwsWhenTelegramIdIsNull() {
        assertThatThrownBy(() -> userService.getByTelegramId(null))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(repository);
    }

    @Test
    void getByTelegramId_returnsFoundUser() {
        User existing = new User(42L, "vic");
        when(repository.findByTelegramId(42L)).thenReturn(Optional.of(existing));

        Optional<User> result = userService.getByTelegramId(42L);

        assertThat(result).contains(existing);
    }

    @Test
    void getByTelegramId_returnsEmptyWhenNotFound() {
        when(repository.findByTelegramId(42L)).thenReturn(Optional.empty());

        Optional<User> result = userService.getByTelegramId(42L);

        assertThat(result).isEmpty();
    }

    @Test
    void getById_throwsWhenIdIsNull() {
        assertThatThrownBy(() -> userService.getById(null))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(repository);
    }

    @Test
    void getById_returnsFoundUser() {
        User existing = new User(42L, "vic");
        when(repository.findById(7L)).thenReturn(Optional.of(existing));

        Optional<User> result = userService.getById(7L);

        assertThat(result).contains(existing);
    }

    @Test
    void getById_returnsEmptyWhenNotFound() {
        when(repository.findById(7L)).thenReturn(Optional.empty());

        Optional<User> result = userService.getById(7L);

        assertThat(result).isEmpty();
    }

    private TrainingPlan plan(long planId) {
        TrainingPlan plan = new TrainingPlan();
        plan.setId(planId);
        return plan;
    }

    @Test
    void setCurrentPlan_throwsWhenPlanHasNoExercises() {
        when(trainingPlanService.getSelectableForUser(7L, 3L)).thenReturn(plan(3L));
        when(planExerciseService.hasExercises(3L)).thenReturn(false);

        assertThatThrownBy(() -> userService.setCurrentPlan(7L, 3L))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
        verifyNoInteractions(sessionService);
    }

    /**
     * Недоступный план не должен обрывать тренировку: сначала проверка плана,
     * только потом побочные эффекты.
     */
    @Test
    void setCurrentPlan_doesNotFinishSessionWhenPlanIsNotAvailable() {
        when(trainingPlanService.getSelectableForUser(7L, 3L))
                .thenThrow(new IllegalArgumentException("Training plan not found or not available for user"));

        assertThatThrownBy(() -> userService.setCurrentPlan(7L, 3L))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(sessionService);
        verify(repository, never()).save(any());
    }

    @Test
    void setCurrentPlan_doesNothingWhenPlanIsAlreadyCurrent() {
        TrainingPlan current = plan(3L);
        User user = new User(42L, "vic");
        user.setCurrentPlan(current);
        when(trainingPlanService.getSelectableForUser(7L, 3L)).thenReturn(current);
        when(planExerciseService.hasExercises(3L)).thenReturn(true);
        when(repository.findById(7L)).thenReturn(Optional.of(user));

        User result = userService.setCurrentPlan(7L, 3L);

        assertThat(result).isSameAs(user);
        verifyNoInteractions(sessionService);
        verify(repository, never()).save(any());
    }

    @Test
    void setCurrentPlan_finishesOpenSessionWhenSwitchingPlan() {
        User user = new User(42L, "vic");
        user.setCurrentPlan(plan(1L));
        TrainingPlan newPlan = plan(3L);
        WorkoutSession openSession = new WorkoutSession();
        openSession.setId(55L);
        when(trainingPlanService.getSelectableForUser(7L, 3L)).thenReturn(newPlan);
        when(planExerciseService.hasExercises(3L)).thenReturn(true);
        when(repository.findById(7L)).thenReturn(Optional.of(user));
        when(sessionService.getOpenSessionForUser(7L)).thenReturn(Optional.of(openSession));
        when(repository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User result = userService.setCurrentPlan(7L, 3L);

        verify(sessionService).finishSession(7L, 55L);
        assertThat(result.getCurrentPlan()).isSameAs(newPlan);
    }

    @Test
    void setCurrentPlan_setsPlanWhenThereIsNoOpenSession() {
        User user = new User(42L, "vic");
        TrainingPlan newPlan = plan(3L);
        when(trainingPlanService.getSelectableForUser(7L, 3L)).thenReturn(newPlan);
        when(planExerciseService.hasExercises(3L)).thenReturn(true);
        when(repository.findById(7L)).thenReturn(Optional.of(user));
        when(sessionService.getOpenSessionForUser(7L)).thenReturn(Optional.empty());
        when(repository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));

        User result = userService.setCurrentPlan(7L, 3L);

        assertThat(result.getCurrentPlan()).isSameAs(newPlan);
        verify(sessionService, never()).finishSession(any(), any());
    }
}
