package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.entity.TrainingPlan;
import org.example.entity.User;
import org.example.repository.TrainingPlanRepository;
import org.example.validation.IdValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Optional;

/**
 * Сервис для работы с программами тренировок: глобальными (доступны всем)
 * и кастомными, принадлежащими конкретному пользователю.
 */
@Service
@RequiredArgsConstructor
public class TrainingPlanService {
    private final TrainingPlanRepository repository;
    private final IdValidator idValidator;

    /**
     * Возвращает планы, доступные пользователю: глобальные планы плюс
     * собственные кастомные планы этого пользователя.
     *
     * @param userId идентификатор пользователя
     * @return доступные планы
     * @throws IllegalArgumentException если {@code userId} равен {@code null} либо не положителен
     */
    @Transactional(readOnly = true)
    public Collection<TrainingPlan> getAvailableForUser(Long userId) {
        idValidator.requirePositive(userId);
        return repository.findAvailableForUser(userId);
    }

    /**
     * Находит кастомный план по идентификатору, принадлежащий указанному
     * пользователю. Используется для проверки права владения перед
     * изменением плана или добавлением в него упражнений — глобальные
     * планы и чужие кастомные планы этим методом не найдутся.
     *
     * @param userId идентификатор пользователя-владельца
     * @param planId идентификатор плана
     * @return найденный план
     * @throws IllegalArgumentException если {@code userId} или {@code planId} равен {@code null}
     *                                  либо не положителен, либо план не найден или не принадлежит
     *                                  пользователю
     */
    @Transactional(readOnly = true)
    public TrainingPlan getOwnedByUserAndId(Long userId, Long planId) {
        idValidator.requirePositive(userId);
        idValidator.requirePositive(planId);
        Optional<TrainingPlan> plan = repository.findByUser_IdAndId(userId, planId);
        if (plan.isEmpty()) {
            throw new IllegalArgumentException("Training plan not found");
        }
        return plan.get();
    }

    /**
     * Находит план по идентификатору при условии, что пользователь может
     * его выбрать: глобальный план, либо кастомный, принадлежащий этому
     * пользователю. Используется для проверки перед созданием сущности,
     * ссылающейся на план (например, {@link org.example.entity.PlanExercise}).
     *
     * @param userId идентификатор пользователя
     * @param planId идентификатор плана
     * @return найденный план
     * @throws IllegalArgumentException если {@code userId} или {@code planId} равен {@code null}
     *                                  либо не положителен, либо план не найден или недоступен
     *                                  пользователю
     */
    @Transactional(readOnly = true)
    public TrainingPlan getSelectableForUser(Long userId, Long planId) {
        idValidator.requirePositive(userId);
        idValidator.requirePositive(planId);
        Optional<TrainingPlan> plan = repository.findSelectableByIdForUser(planId, userId);
        if (plan.isEmpty()) {
            throw new IllegalArgumentException("Training plan not found or not available for user");
        }
        return plan.get();
    }

    /**
     * Создаёт новый кастомный план для указанного пользователя. Владелец
     * берётся из {@code userId}, а не из {@code plan} — вызывающий код
     * (контроллер) отвечает за то, что {@code userId} принадлежит
     * легитимному текущему пользователю.
     *
     * @param userId идентификатор пользователя-владельца
     * @param plan   новый план (без выставленного {@code id})
     * @return созданный план
     * @throws IllegalArgumentException если {@code userId} равен {@code null} либо не положителен,
     *                                  если у {@code plan} уже выставлен {@code id}, либо название
     *                                  плана равно {@code null} или пусто
     */
    @Transactional
    public TrainingPlan createPlan(Long userId, TrainingPlan plan) {
        idValidator.requirePositive(userId);
        if (plan.getId() != null) {
            throw new IllegalArgumentException("Training plan ID must be null for a new plan");
        }
        if (plan.getName() == null || plan.getName().isBlank()) {
            throw new IllegalArgumentException("Name cannot be blank");
        }

        User owner = new User();
        owner.setId(userId);

        plan.setUser(owner);
        plan.setCustom(true);
        return repository.save(plan);
    }
}
