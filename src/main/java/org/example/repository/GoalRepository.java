package org.example.repository;

import org.example.entity.Goal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Репозиторий для работы с целями пользователей ({@link Goal}).
 */
public interface GoalRepository extends JpaRepository<Goal, Long> {

    /**
     * Находит цель по идентификатору при условии, что она принадлежит
     * указанному пользователю. Используется для проверки права владения.
     *
     * @param userId идентификатор пользователя-владельца
     * @param goalId идентификатор цели
     * @return найденная цель, либо {@link Optional#empty()}
     */
    Optional<Goal> findByUser_IdAndId(Long userId, Long goalId);

    /**
     * Находит активную (текущую) цель пользователя по конкретному упражнению
     * плана. Активная цель всегда одна на упражнение — гарантируется частичным
     * уникальным индексом.
     *
     * @param userId         идентификатор пользователя
     * @param planExerciseId идентификатор упражнения плана
     * @return активная цель, либо {@link Optional#empty()}, если активной цели нет
     */
    Optional<Goal> findByUser_IdAndPlanExercise_IdAndActiveTrue(Long userId, Long planExerciseId);

    /**
     * Находит активные цели пользователя по его текущему плану на указанный
     * день недельного сплита — по одной на каждое упражнение плана. Цели
     * других (прошлых) планов пользователя не возвращаются.
     *
     * @param userId      идентификатор пользователя
     * @param dayOfWeekId идентификатор дня недели сплита
     * @return список активных целей на этот день; пустой, если план ещё не выбран
     */
    @Query(value = """
            SELECT g.*
            FROM goals g
            JOIN plan_exercises pe ON pe.id = g.plan_exercise_id
            JOIN users u ON u.id = g.user_id
            WHERE g.user_id = :userId
              AND pe.training_plan_id = u.current_plan_id
              AND pe.day_of_week_id = :dayOfWeekId
              AND g.is_active = TRUE
            """, nativeQuery = true)
    List<Goal> findCurrentGoalsForUserAndDay(@Param("userId") Long userId, @Param("dayOfWeekId") Short dayOfWeekId);

    /**
     * Находит все активные цели пользователя по его текущему плану, независимо
     * от дня недели — по одной на каждое упражнение плана. Цели других
     * (прошлых) планов пользователя не возвращаются.
     *
     * @param userId идентификатор пользователя
     * @return список активных целей пользователя; пустой, если план ещё не выбран
     */
    @Query(value = """
            SELECT g.*
            FROM goals g
            JOIN plan_exercises pe ON pe.id = g.plan_exercise_id
            JOIN users u ON u.id = g.user_id
            WHERE g.user_id = :userId
              AND pe.training_plan_id = u.current_plan_id
              AND g.is_active = TRUE
            """, nativeQuery = true)
    List<Goal> findCurrentGoalsForUser(@Param("userId") Long userId);

    /**
     * Находит последнюю (самую свежую) неактивную цель пользователя по
     * упражнению плана — историческую цель, предшествующую текущей активной.
     *
     * @param userId         идентификатор пользователя
     * @param planExerciseId идентификатор упражнения плана
     * @return последняя неактивная цель, либо {@link Optional#empty()}, если её ещё не было
     */
    Optional<Goal> findFirstByUser_IdAndPlanExercise_IdAndActiveFalseOrderByCreatedAtDesc(Long userId, Long planExerciseId);
}
