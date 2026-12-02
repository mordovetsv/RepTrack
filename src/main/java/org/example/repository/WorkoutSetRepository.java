package org.example.repository;

import org.example.entity.WorkoutSet;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * Репозиторий для работы с фактически выполненными подходами ({@link WorkoutSet}).
 */
public interface WorkoutSetRepository extends JpaRepository<WorkoutSet, Long> {

    /**
     * Находит подход по идентификатору при условии, что он принадлежит
     * указанной тренировке этого пользователя. Используется для проверки
     * права владения.
     *
     * @param setId     идентификатор подхода
     * @param sessionId идентификатор тренировки
     * @param userId    идентификатор пользователя-владельца тренировки
     * @return найденный подход, либо {@link Optional#empty()}
     */
    @Query("SELECT s FROM WorkoutSet s WHERE s.id = :setId AND s.session.id = :sessionId AND s.session.user.id = :userId")
    Optional<WorkoutSet> findByIdAndSessionForUser(@Param("setId") Long setId,
                                                    @Param("sessionId") Long sessionId,
                                                    @Param("userId") Long userId);

    /**
     * Возвращает наибольший номер подхода, уже залогированного в рамках
     * данной тренировки по данной цели, либо {@code 0}, если подходов ещё нет.
     *
     * @param sessionId идентификатор тренировки
     * @param goalId    идентификатор цели
     * @return наибольший номер подхода, либо {@code 0}
     */
    @Query("SELECT COALESCE(MAX(s.setNumber), 0) FROM WorkoutSet s WHERE s.session.id = :sessionId AND s.goal.id = :goalId")
    Integer findMaxSetNumber(@Param("sessionId") Long sessionId, @Param("goalId") Long goalId);

    /**
     * Проверяет, есть ли по данной цели в данной тренировке подход с номером
     * больше указанного. Используется, чтобы разрешать исправление подхода
     * только пока следующий подход по этой же цели ещё не залогирован.
     *
     * @param sessionId идентификатор тренировки
     * @param goalId    идентификатор цели
     * @param setNumber номер подхода, относительно которого проверяем
     * @return {@code true}, если есть более поздний подход по этой цели
     */
    boolean existsBySession_IdAndGoal_IdAndSetNumberGreaterThan(Long sessionId, Long goalId, Integer setNumber);

    /**
     * Находит идентификаторы активных целей, по которым в рамках тренировки уже
     * залогирован хотя бы один подход, но количество подходов ещё меньше
     * целевого — то есть цель "начата, но не закончена". Используется, чтобы
     * запретить переход к другой цели, пока текущая не завершена.
     *
     * @param sessionId       идентификатор тренировки
     * @param excludingGoalId идентификатор цели, которую не нужно учитывать в результате
     * @return идентификаторы незавершённых активных целей (кроме {@code excludingGoalId})
     */
    @Query("SELECT g.id FROM WorkoutSet s JOIN s.goal g WHERE s.session.id = :sessionId AND g.id <> :excludingGoalId "
            + "AND g.active = TRUE "
            + "GROUP BY g.id, g.targetSets HAVING COUNT(s) < g.targetSets")
    List<Long> findInProgressGoalIds(@Param("sessionId") Long sessionId, @Param("excludingGoalId") Long excludingGoalId);

    /**
     * Возвращает все подходы тренировки, по порядку номера.
     *
     * @param sessionId идентификатор тренировки
     * @return список подходов тренировки
     */
    List<WorkoutSet> findBySession_IdOrderBySetNumber(Long sessionId);

    /**
     * Возвращает подходы тренировки по конкретной цели, по порядку номера —
     * это и есть "факт" для табличного экрана одного упражнения.
     *
     * @param sessionId идентификатор тренировки
     * @param goalId    идентификатор цели
     * @return список подходов тренировки по этой цели
     */
    List<WorkoutSet> findBySession_IdAndGoal_IdOrderBySetNumber(Long sessionId, Long goalId);

    /**
     * Находит цели по данному упражнению плана, по которым в рамках тренировки
     * уже залогировано полное целевое количество подходов — то есть упражнение
     * в этой тренировке уже выполнено.
     *
     * @param sessionId      идентификатор тренировки
     * @param planExerciseId идентификатор упражнения плана
     * @return идентификаторы целей, выполненных в этой тренировке по этому упражнению
     */
    @Query("SELECT g.id FROM WorkoutSet s JOIN s.goal g WHERE s.session.id = :sessionId "
            + "AND g.planExercise.id = :planExerciseId "
            + "GROUP BY g.id, g.targetSets HAVING COUNT(s) >= g.targetSets")
    List<Long> findCompletedGoalIdsInSession(@Param("sessionId") Long sessionId,
                                              @Param("planExerciseId") Long planExerciseId);

    /**
     * Находит самый недавно залогированный подход по данной цели —
     * используется, чтобы определить тренировку последней попытки по этой
     * цели.
     *
     * @param goalId идентификатор цели
     * @return самый недавний подход по цели, либо {@link Optional#empty()}, если по цели
     *         ещё не логировали ни одного подхода
     */
    Optional<WorkoutSet> findFirstByGoal_IdOrderByCreatedAtDesc(Long goalId);

    /**
     * Возвращает все подходы по цели в порядке возрастания времени создания —
     * это хронологическая история выполненных подходов по данной цели.
     *
     * @param goalId идентификатор цели
     * @return список подходов по цели в хронологическом порядке
     */
    List<WorkoutSet> findByGoal_IdOrderByCreatedAtAsc(Long goalId);

    /**
     * Считает, сколько подходов по данной цели в рамках данной тренировки
     * выполнены с количеством повторений не меньше указанного.
     *
     * @param sessionId  идентификатор тренировки
     * @param goalId     идентификатор цели
     * @param targetReps минимальное количество повторений, засчитываемое как выполненное
     * @return количество подходов, уложившихся в план по повторениям
     */
    @Query("SELECT COUNT(s) FROM WorkoutSet s WHERE s.session.id = :sessionId AND s.goal.id = :goalId "
            + "AND s.repsDone >= :targetReps")
    long countMeetingTarget(@Param("sessionId") Long sessionId, @Param("goalId") Long goalId,
                             @Param("targetReps") Integer targetReps);
}
