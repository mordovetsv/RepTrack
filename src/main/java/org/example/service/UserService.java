package org.example.service;

import lombok.RequiredArgsConstructor;
import org.example.entity.TrainingPlan;
import org.example.entity.User;
import org.example.repository.UserRepository;
import org.example.validation.IdValidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Сервис для работы с пользователями: поиск и создание по Telegram ID,
 * назначение текущей программы тренировок.
 */
@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepository repository;
    private final PlanExerciseService planExerciseService;
    private final TrainingPlanService trainingPlanService;
    private final WorkoutSessionService sessionService;
    private final IdValidator idValidator;

    /**
     * Находит пользователя по идентификатору Telegram, либо создаёт нового,
     * если он обращается впервые. Если {@code username} не передан, ему
     * присваивается значение "Анонимный пользователь".
     *
     * @param telegramId идентификатор пользователя в Telegram
     * @param username имя пользователя в Telegram, может быть {@code null}
     * @return найденный или новый пользователь
     * @throws IllegalArgumentException если {@code telegramId} равен {@code null} или не положителен
     */
    @Transactional
    public User findOrCreateByTelegramId(Long telegramId, String username) {
        idValidator.requirePositive(telegramId);
        String resolvedUsername = (username != null) ? username : "Анонимный пользователь";
        return repository.findByTelegramId(telegramId)
                .orElseGet(() -> repository.save(new User(telegramId, resolvedUsername)));
    }

    /**
     * Ищет пользователя по идентификатору Telegram без создания нового.
     *
     * @param telegramId идентификатор пользователя в Telegram
     * @return найденный пользователь, либо {@link Optional#empty()}
     * @throws IllegalArgumentException если {@code telegramId} равен {@code null} или не положителен
     */
    @Transactional(readOnly = true)
    public Optional<User> getByTelegramId(Long telegramId) {
        idValidator.requirePositive(telegramId);
        return repository.findByTelegramId(telegramId);
    }

    /**
     * Ищет пользователя по первичному ключу.
     *
     * @param id первичный ключ пользователя
     * @return найденный пользователь, либо {@link Optional#empty()}
     * @throws IllegalArgumentException если {@code id} равен {@code null} или не положителен
     */
    @Transactional(readOnly = true)
    public Optional<User> getById(Long id) {
        idValidator.requirePositive(id);
        return repository.findById(id);
    }

    /**
     * Назначает пользователю план тренировок как текущий. План должен быть
     * доступен пользователю для выбора: глобальный, либо кастомный,
     * принадлежащий этому пользователю (проверяется через
     * {@link TrainingPlanService#getSelectableForUser}). При смене программы
     * незавершённая тренировка пользователя автоматически завершается — одна
     * тренировка не должна смешивать упражнения двух разных программ. Повторный
     * выбор уже текущего плана ничего не меняет.
     *
     * @param userId идентификатор пользователя
     * @param planId идентификатор плана
     * @return обновлённый пользователь
     * @throws IllegalArgumentException если {@code userId} или {@code planId} равен {@code null}
     *                                  либо не положителен, либо пользователь не найден, либо план
     *                                  не найден или недоступен пользователю
     * @throws IllegalStateException    если у плана нет ни одного упражнения
     */
    @Transactional
    public User setCurrentPlan(Long userId, Long planId) {
        idValidator.requirePositive(userId);
        TrainingPlan plan = trainingPlanService.getSelectableForUser(userId, planId);
        if (!planExerciseService.hasExercises(plan.getId())) {
            throw new IllegalStateException("Training plan has no exercises");
        }
        User user = repository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));
        if (user.getCurrentPlan() != null && user.getCurrentPlan().getId().equals(plan.getId())) {
            return user;
        }

        sessionService.getOpenSessionForUser(userId)
                .ifPresent(session -> sessionService.finishSession(userId, session.getId()));
        user.setCurrentPlan(plan);
        return repository.save(user);
    }

}