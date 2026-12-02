package org.example.repository;

import org.example.entity.PlanExercise;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Репозиторий для работы с упражнениями внутри планов ({@link PlanExercise}).
 */
public interface PlanExerciseRepository extends JpaRepository<PlanExercise, Long> {

    /**
     * Находит все упражнения, входящие в указанный план.
     *
     * @param trainingPlanId идентификатор плана
     * @return список упражнений плана
     */
    List<PlanExercise> findByTrainingPlan_Id(Long trainingPlanId);

    /**
     * Проверяет, есть ли у плана хотя бы одно упражнение.
     *
     * @param trainingPlanId идентификатор плана
     * @return {@code true}, если у плана есть хотя бы одна запись
     */
    boolean existsByTrainingPlan_Id(Long trainingPlanId);
}
