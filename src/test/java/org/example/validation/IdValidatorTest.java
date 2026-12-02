package org.example.validation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.assertThatNoException;

class IdValidatorTest {

    private final IdValidator idValidator = new IdValidator();

    @Test
    void requirePositive_throwsWhenIdIsNull() {
        assertThatThrownBy(() -> idValidator.requirePositive(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void requirePositive_throwsWhenIdIsZero() {
        assertThatThrownBy(() -> idValidator.requirePositive(0L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void requirePositive_throwsWhenIdIsNegative() {
        assertThatThrownBy(() -> idValidator.requirePositive(-1L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void requirePositive_doesNotThrowWhenIdIsPositive() {
        assertThatNoException().isThrownBy(() -> idValidator.requirePositive(1L));
    }
}
