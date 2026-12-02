package org.example.service;

import org.example.entity.WorkoutSession;
import org.example.entity.enums.DayOfWeek;
import org.example.repository.WorkoutSessionRepository;
import org.example.validation.IdValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkoutSessionServiceTest {

    private static final long USER_ID = 1L;
    private static final long SESSION_ID = 10L;

    @Mock
    private WorkoutSessionRepository repository;

    private WorkoutSessionService service;

    @BeforeEach
    void setUp() {
        service = new WorkoutSessionService(repository, new IdValidator());
    }

    @Test
    void startSession_throwsWhenUserAlreadyHasOpenSession() {
        when(repository.findByUser_IdAndFinishedAtIsNull(USER_ID))
                .thenReturn(Optional.of(new WorkoutSession()));

        assertThatThrownBy(() -> service.startSession(USER_ID, DayOfWeek.MONDAY))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    /**
     * Гонку между проверкой и вставкой ловит частичный уникальный индекс в базе,
     * поэтому сервис обязан переводить нарушение целостности в то же доменное
     * исключение, что и обычная проверка.
     */
    @Test
    void startSession_translatesConstraintViolationIntoIllegalState() {
        when(repository.findByUser_IdAndFinishedAtIsNull(USER_ID)).thenReturn(Optional.empty());
        when(repository.save(any(WorkoutSession.class)))
                .thenThrow(new DataIntegrityViolationException("uq_workout_sessions_user_open"));

        assertThatThrownBy(() -> service.startSession(USER_ID, DayOfWeek.MONDAY))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void startSession_createsSessionForGivenDay() {
        when(repository.findByUser_IdAndFinishedAtIsNull(USER_ID)).thenReturn(Optional.empty());
        when(repository.save(any(WorkoutSession.class))).thenAnswer(i -> i.getArgument(0));

        WorkoutSession result = service.startSession(USER_ID, DayOfWeek.FRIDAY);

        assertThat(result.getDayOfWeek()).isEqualTo(DayOfWeek.FRIDAY);
        assertThat(result.getUser().getId()).isEqualTo(USER_ID);
        assertThat(result.getFinishedAt()).isNull();
    }

    @Test
    void finishSession_setsFinishedAt() {
        WorkoutSession session = new WorkoutSession();
        session.setId(SESSION_ID);
        when(repository.findByUser_IdAndId(USER_ID, SESSION_ID)).thenReturn(Optional.of(session));
        when(repository.save(any(WorkoutSession.class))).thenAnswer(i -> i.getArgument(0));

        WorkoutSession result = service.finishSession(USER_ID, SESSION_ID);

        assertThat(result.getFinishedAt()).isNotNull();
    }

    @Test
    void finishSession_throwsWhenAlreadyFinished() {
        WorkoutSession session = new WorkoutSession();
        session.setId(SESSION_ID);
        session.setFinishedAt(OffsetDateTime.now());
        when(repository.findByUser_IdAndId(USER_ID, SESSION_ID)).thenReturn(Optional.of(session));

        assertThatThrownBy(() -> service.finishSession(USER_ID, SESSION_ID))
                .isInstanceOf(IllegalStateException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void finishStaleSessions_closesEverythingOlderThanTimeout() {
        WorkoutSession first = new WorkoutSession();
        WorkoutSession second = new WorkoutSession();
        when(repository.findStaleOpenSessions(any(OffsetDateTime.class))).thenReturn(List.of(first, second));

        service.finishStaleSessions();

        ArgumentCaptor<OffsetDateTime> cutoff = ArgumentCaptor.forClass(OffsetDateTime.class);
        verify(repository).findStaleOpenSessions(cutoff.capture());
        assertThat(cutoff.getValue())
                .isCloseTo(OffsetDateTime.now().minusMinutes(120), org.assertj.core.api.Assertions.within(
                        1, java.time.temporal.ChronoUnit.MINUTES));
        assertThat(first.getFinishedAt()).isNotNull();
        assertThat(second.getFinishedAt()).isNotNull();
    }

    @Test
    void getOpenSessionForUser_returnsEmptyWhenNoneOpen() {
        when(repository.findByUser_IdAndFinishedAtIsNull(USER_ID)).thenReturn(Optional.empty());

        assertThat(service.getOpenSessionForUser(USER_ID)).isEmpty();
    }
}
