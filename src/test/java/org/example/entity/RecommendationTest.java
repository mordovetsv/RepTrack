package org.example.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RecommendationTest {

    @Test
    void recommendation_storesUserAndTextAndHasNoGeneratedAtBeforePersist() {
        User user = new User();
        user.setId(1L);

        Recommendation recommendation = new Recommendation(user, "Сделай акцент на жиме");

        assertThat(recommendation.getUser()).isSameAs(user);
        assertThat(recommendation.getText()).isEqualTo("Сделай акцент на жиме");
        assertThat(recommendation.getGeneratedAt()).isNull();
    }

    @Test
    void recommendation_throwsWhenUserIsNull() {
        assertThatThrownBy(() -> new Recommendation(null, "text"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void recommendation_throwsWhenTextIsBlank() {
        User user = new User();
        user.setId(1L);

        assertThatThrownBy(() -> new Recommendation(user, "  "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
