package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.entity.Exercise;
import org.example.entity.PlanExercise;
import org.example.entity.TrainingPlan;
import org.example.entity.enums.DayOfWeek;
import org.example.repository.PlanExerciseRepository;
import org.example.validation.IdValidator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Сервис для работы с упражнениями внутри программ тренировок.
 */
@Service
@RequiredArgsConstructor
public class PlanExerciseService {
    private final PlanExerciseRepository repository;
    private final TrainingPlanService trainingPlanService;
    private final ExerciseService exerciseService;
    private final IdValidator idValidator;

    /**
     * Добавляет упражнение в план на указанный день недели. План должен
     * принадлежать пользователю (проверяется через {@link TrainingPlanService}),
     * а упражнение — быть доступно пользователю для выбора (проверяется через
     * {@link ExerciseService}).
     *
     * @param userId            идентификатор пользователя-владельца плана
     * @param planId            идентификатор плана
     * @param exerciseId        идентификатор упражнения
     * @param dayOfWeek         день недели сплита
     * @param defaultTargetSets дефолтное количество подходов — источник первой цели пользователя
     * @param defaultTargetReps дефолтное количество повторений — источник первой цели пользователя
     * @return созданная запись
     * @throws IllegalArgumentException если {@code userId}, {@code planId} или {@code exerciseId}
     *                                  равен {@code null} либо не положителен, если {@code dayOfWeek}
     *                                  равен {@code null}, если {@code defaultTargetSets}/
     *                                  {@code defaultTargetReps} равны {@code null} либо не
     *                                  положительны, либо план не принадлежит пользователю, либо
     *                                  упражнение недоступно пользователю
     * @throws IllegalStateException    если это упражнение уже добавлено в план на этот день недели
     */
    @Transactional
    public PlanExercise addExercise(Long userId, Long planId, Long exerciseId, DayOfWeek dayOfWeek,
                                     Integer defaultTargetSets, Integer defaultTargetReps) {
        if (dayOfWeek == null) {
            throw new IllegalArgumentException("Day of week cannot be null");
        }
        if (defaultTargetSets == null || defaultTargetSets <= 0) {
            throw new IllegalArgumentException("Default target sets must be positive");
        }
        if (defaultTargetReps == null || defaultTargetReps <= 0) {
            throw new IllegalArgumentException("Default target reps must be positive");
        }
        TrainingPlan plan = trainingPlanService.getOwnedByUserAndId(userId, planId);
        Exercise exercise = exerciseService.getSelectableForUser(userId, exerciseId);

        PlanExercise planExercise = new PlanExercise(plan, exercise, dayOfWeek,
                defaultTargetSets, defaultTargetReps);
        try {
            return repository.save(planExercise);
        } catch (DataIntegrityViolationException e) {
            throw new IllegalStateException("Exercise is already in the plan for this day", e);
        }
    }

    /**
     * Возвращает упражнения плана, при условии что план доступен пользователю
     * для выбора: глобальный, либо кастомный, принадлежащий этому пользователю.
     *
     * @param userId идентификатор пользователя
     * @param planId идентификатор плана
     * @return список упражнений плана
     * @throws IllegalArgumentException если {@code userId} или {@code planId} равен {@code null}
     *                                  либо не положителен, либо план не найден или недоступен
     *                                  пользователю
     */
    @Transactional(readOnly = true)
    public List<PlanExercise> getExercisesForPlan(Long userId, Long planId) {
        TrainingPlan plan = trainingPlanService.getSelectableForUser(userId, planId);
        return repository.findByTrainingPlan_Id(plan.getId());
    }

    /**
     * Возвращает упражнения плана, сгруппированные по дню недельного сплита —
     * и список дней сплита, и упражнения каждого дня получаются из одного и
     * того же результата одним запросом к БД (через {@link #getExercisesForPlan}),
     * без отдельных запросов на каждый экран. Объём данных плана небольшой,
     * так что группировка в памяти дешевле лишнего похода в базу. Порядок
     * ключей — по дням недели ({@link EnumMap}).
     *
     * @param userId идентификатор пользователя
     * @param planId идентификатор плана
     * @return упражнения плана, сгруппированные по дню недели
     * @throws IllegalArgumentException если {@code userId} или {@code planId} равен {@code null}
     *                                  либо не положителен, либо план не найден или недоступен
     *                                  пользователю
     */
    @Transactional(readOnly = true)
    public Map<DayOfWeek, List<PlanExercise>> getExercisesForPlanGroupedByDay(Long userId, Long planId) {
        List<PlanExercise> exercises = getExercisesForPlan(userId, planId);
        return exercises.stream()
                .collect(Collectors.groupingBy(
                        PlanExercise::getDayOfWeek,
                        () -> new EnumMap<>(DayOfWeek.class),
                        Collectors.toList()));
    }

    /**
     * Находит упражнение плана по идентификатору, без проверки доступности
     * его плана пользователю. Используется только как внутренний билдинг-блок
     * {@link #getSelectableForUser} — самостоятельно вызывать этот метод из
     * другого сервиса, когда результат отдаётся или используется от имени
     * конкретного пользователя, не следует, поскольку он не проверяет права
     * доступа к плану.
     *
     * @param planExerciseId идентификатор упражнения плана
     * @return найденная запись
     * @throws IllegalArgumentException если {@code planExerciseId} равен {@code null} либо не
     *                                  положителен, либо запись не найдена
     */
    @Transactional(readOnly = true)
    public PlanExercise getById(Long planExerciseId) {
        idValidator.requirePositive(planExerciseId);
        Optional<PlanExercise> planExercise = repository.findById(planExerciseId);
        if (planExercise.isEmpty()) {
            throw new IllegalArgumentException("Plan exercise not found");
        }
        return planExercise.get();
    }

    /**
     * Находит упражнение плана по идентификатору при условии, что план,
     * которому оно принадлежит, доступен пользователю для выбора: глобальный,
     * либо кастомный, принадлежащий этому пользователю. Используется другими
     * сервисами (например, {@link GoalService}), которым нужно резолвить
     * {@link PlanExercise} по id от имени конкретного пользователя.
     *
     * @param userId         идентификатор пользователя
     * @param planExerciseId идентификатор упражнения плана
     * @return найденная запись
     * @throws IllegalArgumentException если {@code userId} или {@code planExerciseId} равен
     *                                  {@code null} либо не положителен, либо запись не найдена,
     *                                  либо её план не найден или недоступен пользователю
     */
    @Transactional(readOnly = true)
    public PlanExercise getSelectableForUser(Long userId, Long planExerciseId) {
        PlanExercise planExercise = getById(planExerciseId);
        trainingPlanService.getSelectableForUser(userId, planExercise.getTrainingPlan().getId());
        return planExercise;
    }

    /**
     * Проверяет, есть ли у плана хотя бы одно упражнение.
     *
     * @param planId идентификатор плана
     * @return {@code true}, если план содержит хотя бы одно упражнение
     * @throws IllegalArgumentException если {@code planId} равен {@code null} либо не положителен
     */
    @Transactional(readOnly = true)
    public boolean hasExercises(Long planId) {
        idValidator.requirePositive(planId);
        return repository.existsByTrainingPlan_Id(planId);
    }
}
