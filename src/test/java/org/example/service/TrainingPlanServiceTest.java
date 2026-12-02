package org.example.service;

import org.example.entity.TrainingPlan;
import org.example.repository.TrainingPlanRepository;
import org.example.validation.IdValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TrainingPlanServiceTest {

    private static final long USER_ID = 1L;
    private static final long PLAN_ID = 3L;

    @Mock
    private TrainingPlanRepository repository;

    private TrainingPlanService service;

    @BeforeEach
    void setUp() {
        service = new TrainingPlanService(repository, new IdValidator());
    }

    @Test
    void createPlan_marksPlanCustomAndOwnedByUser() {
        TrainingPlan plan = new TrainingPlan();
        plan.setName("Push Pull Legs");
        when(repository.save(any(TrainingPlan.class))).thenAnswer(i -> i.getArgument(0));

        TrainingPlan result = service.createPlan(USER_ID, plan);

        assertThat(result.isCustom()).isTrue();
        assertThat(result.getUser().getId()).isEqualTo(USER_ID);
    }

    @Test
    void createPlan_throwsWhenNameIsBlank() {
        TrainingPlan plan = new TrainingPlan();
        plan.setName(" ");

        assertThatThrownBy(() -> service.createPlan(USER_ID, plan))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void createPlan_throwsWhenIdIsAlreadySet() {
        TrainingPlan plan = new TrainingPlan();
        plan.setId(PLAN_ID);
        plan.setName("Push Pull Legs");

        assertThatThrownBy(() -> service.createPlan(USER_ID, plan))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void getSelectableForUser_throwsWhenPlanIsNotAvailable() {
        when(repository.findSelectableByIdForUser(PLAN_ID, USER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getSelectableForUser(USER_ID, PLAN_ID))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void getOwnedByUserAndId_throwsWhenPlanIsNotOwned() {
        when(repository.findByUser_IdAndId(USER_ID, PLAN_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getOwnedByUserAndId(USER_ID, PLAN_ID))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
