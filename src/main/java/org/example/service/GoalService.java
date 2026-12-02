package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.entity.Goal;
import org.example.entity.PlanExercise;
import org.example.entity.enums.DayOfWeek;
import org.example.factory.GoalFactory;
import org.example.repository.GoalRepository;
import org.example.validation.IdValidator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * Сервис для работы с целями пользователей по упражнениям внутри плана
 * тренировок.
 */
@Service
@RequiredArgsConstructor
public class GoalService {
    private final GoalRepository repository;
    private final PlanExerciseService planExerciseService;
    private final GoalFactory goalFactory;
    private final IdValidator idValidator;

    /**
     * Создаёт первую цель пользователя по упражнению внутри плана, беря
     * количество подходов и повторений из дефолтной схемы самого упражнения
     * плана ({@link PlanExercise#getDefaultTargetSets()}/
     * {@link PlanExercise#getDefaultTargetReps()}) — вызывающий код передаёт
     * только вес, потому что он сугубо индивидуален и не входит в дефолтную
     * схему. Разрешено, только пока по этому упражнению у пользователя нет
     * активной цели — все последующие цели создаются через {@link #updateGoal}.
     *
     * @param userId         идентификатор пользователя
     * @param planExerciseId идентификатор упражнения внутри плана
     * @param weightGrams    стартовый рабочий вес в граммах
     * @return созданная цель
     * @throws IllegalArgumentException если {@code userId} или {@code planExerciseId} равен
     *                                  {@code null} либо не положителен, если {@code weightGrams} равен
     *                                  {@code null} либо отрицателен, либо упражнение плана не найдено
     *                                  или его план недоступен пользователю
     * @throws IllegalStateException    если по этому упражнению у пользователя уже есть активная цель
     */
    @Transactional
    public Goal createGoalFromPlanDefaults(Long userId, Long planExerciseId, Integer weightGrams) {
        idValidator.requirePositive(userId);
        PlanExercise planExercise = planExerciseService.getSelectableForUser(userId, planExerciseId);
        Optional<Goal> active = repository.findByUser_IdAndPlanExercise_IdAndActiveTrue(userId, planExerciseId);
        if (active.isPresent()) {
            throw new IllegalStateException("There is already an active goal for this exercise");
        }
        return saveNewGoal(userId, planExercise,
                planExercise.getDefaultTargetSets(), planExercise.getDefaultTargetReps(), weightGrams);
    }

    /**
     * Находит цель по идентификатору при условии, что она принадлежит
     * указанному пользователю. Используется для проверки права владения
     * перед изменением цели.
     *
     * @param userId идентификатор пользователя-владельца
     * @param goalId идентификатор цели
     * @return найденная цель
     * @throws IllegalArgumentException если {@code userId} или {@code goalId} равен {@code null}
     *                                  либо не положителен, либо цель не найдена или не принадлежит
     *                                  пользователю
     */
    @Transactional(readOnly = true)
    public Goal getOwnedByUserAndId(Long userId, Long goalId) {
        idValidator.requirePositive(userId);
        idValidator.requirePositive(goalId);
        Optional<Goal> goal = repository.findByUser_IdAndId(userId, goalId);
        if (goal.isEmpty()) {
            throw new IllegalArgumentException("Goal not found");
        }
        return goal.get();
    }

    /**
     * Возвращает активную (текущую) цель пользователя по конкретному
     * упражнению плана. Активная цель может быть уже выполнена
     * ({@code achievedAt != null}) — она остаётся текущей до тех пор, пока
     * пользователь не создаст новую через {@link #updateGoal}.
     *
     * @param userId         идентификатор пользователя
     * @param planExerciseId идентификатор упражнения плана
     * @return активная цель, либо {@link Optional#empty()}, если активной цели нет
     * @throws IllegalArgumentException если {@code userId} или {@code planExerciseId} равен
     *                                  {@code null} либо не положителен
     */
    @Transactional(readOnly = true)
    public Optional<Goal> getCurrentGoalForPlanExercise(Long userId, Long planExerciseId) {
        idValidator.requirePositive(userId);
        idValidator.requirePositive(planExerciseId);
        return repository.findByUser_IdAndPlanExercise_IdAndActiveTrue(userId, planExerciseId);
    }

    /**
     * Возвращает активные цели пользователя по его текущему плану на указанный
     * день недельного сплита — по одной на каждое упражнение плана. Цели
     * прошлых планов не попадают: они остаются в базе нетронутыми, чтобы при
     * возврате к программе пользователь продолжил с того же места.
     *
     * @param userId    идентификатор пользователя
     * @param dayOfWeek день недели сплита
     * @return список активных целей на этот день
     * @throws IllegalArgumentException если {@code userId} равен {@code null} либо не положителен,
     *                                  или {@code dayOfWeek} равен {@code null}
     */
    @Transactional(readOnly = true)
    public List<Goal> getCurrentGoalsForUserAndDay(Long userId, DayOfWeek dayOfWeek) {
        idValidator.requirePositive(userId);
        if (dayOfWeek == null) {
            throw new IllegalArgumentException("Day of week cannot be null");
        }
        return repository.findCurrentGoalsForUserAndDay(userId, dayOfWeek.getId());
    }

    /**
     * Возвращает все активные цели пользователя по его текущему плану,
     * независимо от дня недели — по одной на каждое упражнение плана. Цели
     * прошлых планов не попадают.
     *
     * @param userId идентификатор пользователя
     * @return список активных целей пользователя
     * @throws IllegalArgumentException если {@code userId} равен {@code null} либо не положителен
     */
    @Transactional(readOnly = true)
    public List<Goal> getCurrentGoalsForUser(Long userId) {
        idValidator.requirePositive(userId);
        return repository.findCurrentGoalsForUser(userId);
    }

    /**
     * Возвращает последнюю неактивную (предыдущую) цель пользователя по
     * упражнению плана — с какого уровня пользователь пришёл к текущей цели.
     * Используется для контекста рекомендаций.
     *
     * @param userId         идентификатор пользователя
     * @param planExerciseId идентификатор упражнения плана
     * @return предыдущая цель, либо {@link Optional#empty()}, если её ещё не было
     * @throws IllegalArgumentException если {@code userId} или {@code planExerciseId} равен
     *                                  {@code null} либо не положителен
     */
    @Transactional(readOnly = true)
    public Optional<Goal> getPreviousGoalForPlanExercise(Long userId, Long planExerciseId) {
        idValidator.requirePositive(userId);
        idValidator.requirePositive(planExerciseId);
        return repository.findFirstByUser_IdAndPlanExercise_IdAndActiveFalseOrderByCreatedAtDesc(
                userId, planExerciseId);
    }

    /**
     * "Обновляет" цель — снаружи это выглядит как правка, но цели неизменяемы:
     * под капотом текущая цель деактивируется ({@code isActive} сбрасывается),
     * и атомарно, в той же транзакции, создаётся новая активная — с новыми
     * целевыми показателями по тому же упражнению плана. Используется как для
     * прогрессии (план выполнен, повышаем нагрузку), так и для исправления
     * ошибочно введённых значений. {@code achievedAt} старой цели при этом не
     * трогается: он фиксирует только реальное выполнение (BR-4), а не замену.
     * <p>
     * Количество подходов не передаётся: по BR-2 оно постоянно в рамках
     * программы и берётся из дефолтов плана ({@link PlanExercise#getDefaultTargetSets()}),
     * меняются только повторения и вес.
     *
     * @param userId     идентификатор пользователя-владельца
     * @param goalId     идентификатор активной цели, которую нужно заменить
     * @param targetReps целевое количество повторений в подходе новой цели
     * @param weightGrams целевой рабочий вес новой цели в граммах
     * @return созданная (новая, активная) цель
     * @throws IllegalArgumentException если {@code userId} или {@code goalId} равен {@code null}
     *                                  либо не положителен, если {@code targetReps} равен {@code null}
     *                                  либо не положителен, если {@code weightGrams} равен {@code null}
     *                                  либо отрицателен, либо цель не найдена или не принадлежит
     *                                  пользователю
     * @throws IllegalStateException    если цель не активна
     */
    @Transactional
    public Goal updateGoal(Long userId, Long goalId,
                            Integer targetReps, Integer weightGrams) {
        Goal current = getOwnedByUserAndId(userId, goalId);
        if (!current.isActive()) {
            throw new IllegalStateException("Goal is not active");
        }
        current.deactivate();
        // UPDATE должен уйти в базу раньше INSERT новой цели: с IDENTITY вставка
        // выполняется сразу при save(), а обновление Hibernate иначе отложит до
        // flush, и уникальный индекс "одна активная цель" увидит обе цели активными.
        repository.saveAndFlush(current);

        PlanExercise planExercise = planExerciseService.getSelectableForUser(
                userId, current.getPlanExercise().getId());
        // Подходы постоянны в рамках программы — берутся из дефолтов плана (BR-2)
        return saveNewGoal(userId, planExercise, planExercise.getDefaultTargetSets(), targetReps, weightGrams);
    }

    /**
     * Собирает и сохраняет новую активную цель. Единственное место, где цель
     * вставляется в базу, — публично не выставляется, чтобы новую цель нельзя
     * было создать в обход {@link #createGoalFromPlanDefaults} (первая цель) и
     * {@link #updateGoal} (все последующие). Уникальный индекс "одна активная
     * цель на упражнение" страхует от гонки, например двойного нажатия.
     *
     * @throws IllegalStateException если по этому упражнению у пользователя уже есть активная цель
     */
    private Goal saveNewGoal(Long userId, PlanExercise planExercise,
                              Integer targetSets, Integer targetReps, Integer weightGrams) {
        Goal goal = goalFactory.create(userId, planExercise, targetSets, targetReps, weightGrams);
        try {
            return repository.save(goal);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalStateException("There is already an active goal for this exercise", e);
        }
    }
}
