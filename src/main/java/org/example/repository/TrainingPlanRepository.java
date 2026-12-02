package org.example.repository;

import org.example.entity.TrainingPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Репозиторий для работы с программами тренировок ({@link TrainingPlan}).
 */
public interface TrainingPlanRepository extends JpaRepository<TrainingPlan, Long> {

    /**
     * Находит все планы, доступные пользователю: глобальные (не кастомные)
     * плюс собственные кастомные планы этого пользователя.
     *
     * @param userId идентификатор пользователя
     * @return список доступных планов
     */
    @Query("SELECT p FROM TrainingPlan p WHERE p.custom = false OR p.user.id = :userId")
    List<TrainingPlan> findAvailableForUser(@Param("userId") Long userId);

    /**
     * Находит кастомный план по идентификатору при условии, что он
     * принадлежит указанному пользователю. Используется для проверки права
     * владения перед изменением плана.
     *
     * @param userId идентификатор пользователя-владельца
     * @param planId идентификатор плана
     * @return найденный план, либо {@link Optional#empty()}
     */
    Optional<TrainingPlan> findByUser_IdAndId(Long userId, Long planId);

    /**
     * Находит план по идентификатору при условии, что он доступен указанному
     * пользователю для выбора: глобальный, либо кастомный, принадлежащий
     * этому пользователю.
     *
     * @param planId идентификатор плана
     * @param userId идентификатор пользователя
     * @return найденный план, либо {@link Optional#empty()}
     */
    @Query("SELECT p FROM TrainingPlan p WHERE p.id = :planId AND (p.custom = false OR p.user.id = :userId)")
    Optional<TrainingPlan> findSelectableByIdForUser(@Param("planId") Long planId, @Param("userId") Long userId);
}
