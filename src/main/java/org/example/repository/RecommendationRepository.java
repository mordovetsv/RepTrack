package org.example.repository;

import org.example.entity.Recommendation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Репозиторий для работы с рекомендациями ({@link Recommendation}).
 */
public interface RecommendationRepository extends JpaRepository<Recommendation, Long> {

    /**
     * Находит последнюю рекомендацию пользователя по времени генерации.
     *
     * @param userId идентификатор пользователя
     * @return последняя рекомендация, либо {@link Optional#empty()}, если рекомендаций ещё нет
     */
    Optional<Recommendation> findFirstByUser_IdOrderByGeneratedAtDesc(Long userId);
}
