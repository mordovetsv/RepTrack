package org.example.service;

import org.example.entity.BodyWeightMeasurement;
import org.example.repository.BodyWeightMeasurementRepository;
import org.example.validation.IdValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;


import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BodyWeightMeasurementServiceTest {

    private static final long USER_ID = 1L;

    @Mock
    private BodyWeightMeasurementRepository repository;

    private BodyWeightMeasurementService service;

    @BeforeEach
    void setUp() {
        service = new BodyWeightMeasurementService(repository, new IdValidator());
    }

    @Test
    void logWeight_throwsWhenWeightIsNotPositive() {
        assertThatThrownBy(() -> service.logWeight(USER_ID, 0))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void logWeight_throwsWhenWeightIsNull() {
        assertThatThrownBy(() -> service.logWeight(USER_ID, null))
                .isInstanceOf(IllegalArgumentException.class);

        verify(repository, never()).save(any());
    }

    @Test
    void logWeight_savesMeasurementForUser() {
        when(repository.save(any(BodyWeightMeasurement.class))).thenAnswer(i -> i.getArgument(0));

        BodyWeightMeasurement result = service.logWeight(USER_ID, 82_500);

        assertThat(result.getUser().getId()).isEqualTo(USER_ID);
        assertThat(result.getWeightGrams()).isEqualTo(82_500);
    }
}
