package org.example.service;

import org.example.entity.Exercise;
import org.example.repository.ExerciseRepository;
import org.example.validation.IdValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExerciseServiceTest {

    private static final long USER_ID = 1L;
    private static final long EXERCISE_ID = 5L;

    @Mock
    private ExerciseRepository repository;

    private ExerciseService service;

    @BeforeEach
    void setUp() {
        service = new ExerciseService(repository, new IdValidator());
    }

    @Test
    void addExercise_throwsWhenNameIsBlank() {
        Exercise exercise = new Exercise();
        exercise.setName("  ");

        assertThatThrownBy(() -> service.addExercise(USER_ID, exercise))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addExercise_throwsWhenIdIsAlreadySet() {
        Exercise exercise = new Exercise();
        exercise.setId(EXERCISE_ID);
        exercise.setName("Жим лёжа");

        assertThatThrownBy(() -> service.addExercise(USER_ID, exercise))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void addExercise_marksExerciseCustomAndOwnedByUser() {
        Exercise exercise = new Exercise();
        exercise.setName("Жим лёжа");

        service.addExercise(USER_ID, exercise);

        assertThat(exercise.isCustom()).isTrue();
        assertThat(exercise.getUser().getId()).isEqualTo(USER_ID);
        verify(repository).save(exercise);
    }

    /** Упражнение, на которое ссылается план, база удалить не даст. */
    @Test
    void deleteExercise_translatesConstraintViolationIntoIllegalState() {
        Exercise exercise = new Exercise();
        exercise.setId(EXERCISE_ID);
        when(repository.findByUser_IdAndId(USER_ID, EXERCISE_ID)).thenReturn(Optional.of(exercise));
        doThrow(new DataIntegrityViolationException("fk_plan_exercises_exercise"))
                .when(repository).flush();

        assertThatThrownBy(() -> service.deleteExercise(USER_ID, EXERCISE_ID))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void deleteExercise_throwsWhenExerciseIsNotOwnedByUser() {
        when(repository.findByUser_IdAndId(USER_ID, EXERCISE_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteExercise(USER_ID, EXERCISE_ID))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).deleteById(any());
    }

    @Test
    void updateName_throwsWhenNewNameIsBlank() {
        assertThatThrownBy(() -> service.updateName(USER_ID, EXERCISE_ID, " "))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void updateMuscleGroups_throwsWhenSetIsEmpty() {
        assertThatThrownBy(() -> service.updateMuscleGroups(USER_ID, EXERCISE_ID, java.util.Set.of()))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }
}
