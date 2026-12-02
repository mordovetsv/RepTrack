package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.entity.Goal;
import org.example.entity.WorkoutSession;
import org.example.entity.WorkoutSet;
import org.example.repository.WorkoutSetRepository;
import org.example.validation.IdValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Сервис для логирования и правки подходов в рамках тренировки.
 */
@Service
@RequiredArgsConstructor
public class WorkoutSetService {
    private final WorkoutSetRepository repository;
    private final WorkoutSessionService sessionService;
    private final GoalService goalService;
    private final IdValidator idValidator;

    /**
     * Логирует новый подход по цели в рамках тренировки. Номер подхода
     * вычисляется сервисом автоматически, вес берётся из цели — вызывающий
     * код передаёт только фактическое количество повторений. Нельзя логировать
     * подход в уже завершённую тренировку, по уже достигнутой цели, а также нельзя
     * начать новую цель, пока в этой тренировке есть другая цель, начатая, но
     * не закрытая до целевого количества подходов.
     *
     * @param userId    идентификатор пользователя
     * @param sessionId идентификатор тренировки
     * @param goalId    идентификатор цели
     * @param repsDone  фактическое количество выполненных повторений
     * @return залогированный подход
     * @throws IllegalArgumentException если {@code userId}/{@code sessionId}/{@code goalId} равны
     *                                  {@code null} либо не положительны, если {@code repsDone} равен
     *                                  {@code null} либо отрицателен, либо тренировка/цель не найдены
     *                                  или не принадлежат пользователю
     * @throws IllegalStateException    если тренировка уже завершена, цель не активна, упражнение
     *                                  цели относится к другому дню сплита, чем сама тренировка, это
     *                                  упражнение в тренировке уже выполнено по другой цели, по цели
     *                                  уже залогировано целевое количество подходов, либо в этой
     *                                  тренировке есть другая незакрытая цель
     */
    @Transactional
    public WorkoutSet addSet(Long userId, Long sessionId, Long goalId, Integer repsDone) {
        if (repsDone == null || repsDone < 0) {
            throw new IllegalArgumentException("Reps done cannot be negative");
        }

        WorkoutSession session = sessionService.getOwnedByUserAndId(userId, sessionId);
        if (session.getFinishedAt() != null) {
            throw new IllegalStateException("Workout session is already finished");
        }

        Goal goal = goalService.getOwnedByUserAndId(userId, goalId);
        if (!goal.isActive()) {
            throw new IllegalStateException("Goal is not active");
        }
        if (goal.getPlanExercise().getDayOfWeek() != session.getDayOfWeek()) {
            throw new IllegalStateException("Goal's exercise does not belong to this session's day");
        }
        requireExerciseNotCompletedInSession(sessionId, goal);

        if (!repository.findInProgressGoalIds(sessionId, goalId).isEmpty()) {
            throw new IllegalStateException("Finish the goal already in progress before starting another one");
        }

        int nextSetNumber = repository.findMaxSetNumber(sessionId, goalId) + 1;
        if (nextSetNumber > goal.getTargetSets()) {
            throw new IllegalStateException("Target number of sets for this goal is already logged");
        }

        WorkoutSet set = new WorkoutSet(session, goal, nextSetNumber, repsDone, goal.getWeightGrams());

        return repository.save(set);
    }

    /**
     * Исправляет количество повторений уже залогированного подхода.
     * Разрешено только до тех пор, пока по этой же цели в этой же тренировке
     * не залогирован следующий подход.
     *
     * @param userId    идентификатор пользователя
     * @param sessionId идентификатор тренировки
     * @param setId     идентификатор подхода
     * @param repsDone  новое фактическое количество выполненных повторений
     * @return обновлённый подход
     * @throws IllegalArgumentException если {@code userId}/{@code sessionId}/{@code setId} равны
     *                                  {@code null} либо не положительны, если {@code repsDone} равен
     *                                  {@code null} либо отрицателен, либо подход не найден или не
     *                                  принадлежит этой тренировке/пользователю
     * @throws IllegalStateException    если тренировка уже завершена, либо по этой же цели уже
     *                                  залогирован следующий подход
     */
    @Transactional
    public WorkoutSet updateSet(Long userId, Long sessionId, Long setId, Integer repsDone) {
        idValidator.requirePositive(userId);
        idValidator.requirePositive(sessionId);
        idValidator.requirePositive(setId);
        if (repsDone == null || repsDone < 0) {
            throw new IllegalArgumentException("Reps done cannot be negative");
        }

        Optional<WorkoutSet> found = repository.findByIdAndSessionForUser(setId, sessionId, userId);
        if (found.isEmpty()) {
            throw new IllegalArgumentException("Workout set not found");
        }
        WorkoutSet set = found.get();
        if (set.getSession().getFinishedAt() != null) {
            throw new IllegalStateException("Cannot edit a set of a finished workout session");
        }

        boolean hasLaterSet = repository.existsBySession_IdAndGoal_IdAndSetNumberGreaterThan(
                sessionId, set.getGoal().getId(), set.getSetNumber());
        if (hasLaterSet) {
            throw new IllegalStateException("Cannot edit a set once the next set for this goal is logged");
        }

        set.setRepsDone(repsDone);
        return repository.save(set);
    }

    /**
     * Заполняет недостающие подходы по цели нулевыми повторениями, доводя их
     * количество до целевого — используется, когда пользователь завершает
     * работу по цели раньше, не выполнив все запланированные подходы.
     * Идемпотентен: если подходов уже достаточно, ничего не делает.
     *
     * @param userId    идентификатор пользователя
     * @param sessionId идентификатор тренировки
     * @param goalId    идентификатор цели
     * @throws IllegalArgumentException если {@code userId}/{@code sessionId}/{@code goalId} равны
     *                                  {@code null} либо не положительны, либо тренировка/цель не
     *                                  найдены или не принадлежат пользователю
     * @throws IllegalStateException    если тренировка уже завершена, цель не активна, упражнение
     *                                  цели относится к другому дню сплита, чем сама тренировка, либо
     *                                  это упражнение в тренировке уже выполнено по другой цели
     */
    @Transactional
    public void completeGoalInSession(Long userId, Long sessionId, Long goalId) {
        WorkoutSession session = sessionService.getOwnedByUserAndId(userId, sessionId);
        if (session.getFinishedAt() != null) {
            throw new IllegalStateException("Workout session is already finished");
        }
        Goal goal = goalService.getOwnedByUserAndId(userId, goalId);
        if (!goal.isActive()) {
            throw new IllegalStateException("Goal is not active");
        }
        if (goal.getPlanExercise().getDayOfWeek() != session.getDayOfWeek()) {
            throw new IllegalStateException("Goal's exercise does not belong to this session's day");
        }
        requireExerciseNotCompletedInSession(sessionId, goal);

        int alreadyLogged = repository.findMaxSetNumber(sessionId, goalId);
        for (int setNumber = alreadyLogged + 1; setNumber <= goal.getTargetSets(); setNumber++) {
            repository.save(new WorkoutSet(session, goal, setNumber, 0, goal.getWeightGrams()));
        }
    }

    /**
     * Возвращает все подходы тренировки, по порядку номера.
     *
     * @param userId    идентификатор пользователя-владельца тренировки
     * @param sessionId идентификатор тренировки
     * @return список подходов тренировки
     * @throws IllegalArgumentException если {@code userId} или {@code sessionId} равен {@code null}
     *                                  либо не положителен, либо тренировка не найдена или не
     *                                  принадлежит пользователю
     */
    @Transactional(readOnly = true)
    public List<WorkoutSet> getSetsForSession(Long userId, Long sessionId) {
        sessionService.getOwnedByUserAndId(userId, sessionId);
        return repository.findBySession_IdOrderBySetNumber(sessionId);
    }

    /**
     * Возвращает подходы тренировки по конкретной цели, по порядку номера —
     * "факт" для табличного экрана одного упражнения (в паре с целью как
     * "планом").
     *
     * @param userId    идентификатор пользователя-владельца тренировки
     * @param sessionId идентификатор тренировки
     * @param goalId    идентификатор цели
     * @return список подходов тренировки по этой цели
     * @throws IllegalArgumentException если {@code userId}/{@code sessionId}/{@code goalId} равны
     *                                  {@code null} либо не положительны, либо тренировка не найдена
     *                                  или не принадлежит пользователю
     */
    @Transactional(readOnly = true)
    public List<WorkoutSet> getSetsForGoalInSession(Long userId, Long sessionId, Long goalId) {
        sessionService.getOwnedByUserAndId(userId, sessionId);
        idValidator.requirePositive(goalId);
        return repository.findBySession_IdAndGoal_IdOrderBySetNumber(sessionId, goalId);
    }

    /**
     * Возвращает все подходы по цели в хронологическом порядке (по возрастанию
     * времени создания). Перед выборкой проверяется, что цель принадлежит
     * пользователю.
     *
     * @param userId идентификатор пользователя-владельца
     * @param goalId идентификатор цели
     * @return список подходов по цели в хронологическом порядке
     * @throws IllegalArgumentException если {@code userId} или {@code goalId} равен {@code null}
     *                                  либо не положителен, либо цель не найдена или не принадлежит
     *                                  пользователю
     */
    @Transactional(readOnly = true)
    public List<WorkoutSet> getSetsForGoal(Long userId, Long goalId) {
        goalService.getOwnedByUserAndId(userId, goalId);
        return repository.findByGoal_IdOrderByCreatedAtAsc(goalId);
    }

    /**
     * Возвращает цель, которая действует по упражнению плана в рамках данной
     * тренировки, — то есть то, что показывать как "план" на экране упражнения.
     * Если упражнение в этой тренировке уже выполнено по какой-то цели (в том
     * числе уже закрытой, потому что её успели продвинуть), возвращается она:
     * обновлённая цель начинает действовать только со следующей тренировки.
     * Иначе — текущая цель по упражнению.
     *
     * @param userId         идентификатор пользователя-владельца тренировки
     * @param sessionId      идентификатор тренировки
     * @param planExerciseId идентификатор упражнения плана
     * @return действующая в этой тренировке цель, либо {@link Optional#empty()}, если целей по
     *         этому упражнению у пользователя ещё не было
     * @throws IllegalArgumentException если {@code userId}/{@code sessionId}/{@code planExerciseId}
     *                                  равны {@code null} либо не положительны, либо тренировка не
     *                                  найдена или не принадлежит пользователю
     */
    @Transactional(readOnly = true)
    public Optional<Goal> getGoalForSession(Long userId, Long sessionId, Long planExerciseId) {
        sessionService.getOwnedByUserAndId(userId, sessionId);
        idValidator.requirePositive(planExerciseId);
        List<Long> completed = repository.findCompletedGoalIdsInSession(sessionId, planExerciseId);
        if (!completed.isEmpty()) {
            return Optional.of(goalService.getOwnedByUserAndId(userId, completed.get(0)));
        }
        return goalService.getCurrentGoalForPlanExercise(userId, planExerciseId);
    }

    /**
     * Запрещает логировать подходы по цели, если это же упражнение в данной
     * тренировке уже выполнено по другой цели, — обновлённая цель действует
     * только со следующей тренировки.
     */
    private void requireExerciseNotCompletedInSession(Long sessionId, Goal goal) {
        List<Long> completed = repository.findCompletedGoalIdsInSession(
                sessionId, goal.getPlanExercise().getId());
        if (completed.stream().anyMatch(id -> !id.equals(goal.getId()))) {
            throw new IllegalStateException(
                    "Exercise is already completed in this session; the updated goal applies from the next one");
        }
    }

    /**
     * Проверяет, выполнен ли план по цели в последней попытке (тренировке,
     * где по этой цели вообще логировались подходы) — залогировано ровно
     * {@code targetSets} подходов, и в каждом {@code repsDone >= targetReps}.
     * Вес отдельно не проверяется: он всегда копируется из цели в момент
     * логирования ({@link #addSet}), поэтому гарантированно верен. Это чисто
     * информационная проверка — используется, например, чтобы решить,
     * показывать ли пользователю предложение продвинуть цель (см.
     * {@link GoalService#updateGoal}); сама она ничего не меняет.
     *
     * @param userId идентификатор пользователя-владельца
     * @param goalId идентификатор цели
     * @return {@code true}, если план по цели выполнен в последней попытке
     * @throws IllegalArgumentException если {@code userId} или {@code goalId} равен {@code null}
     *                                  либо не положителен, либо цель не найдена или не принадлежит
     *                                  пользователю
     */
    @Transactional(readOnly = true)
    public boolean isGoalAchieved(Long userId, Long goalId) {
        Goal goal = goalService.getOwnedByUserAndId(userId, goalId);

        Optional<WorkoutSet> lastSet = repository.findFirstByGoal_IdOrderByCreatedAtDesc(goalId);
        if (lastSet.isEmpty()) {
            return false;
        }
        Long lastSessionId = lastSet.get().getSession().getId();

        int logged = repository.findMaxSetNumber(lastSessionId, goalId);
        if (logged < goal.getTargetSets()) {
            return false;
        }
        long meetingTarget = repository.countMeetingTarget(lastSessionId, goalId, goal.getTargetReps());
        return meetingTarget >= goal.getTargetSets();
    }
}
