package org.example.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Цель пользователя по конкретному упражнению внутри тренировочного плана —
 * живёт, пока не будет достигнута, и не привязана к конкретной тренировке
 * напрямую. Связь с {@link WorkoutSession} устанавливается через день недели
 * из {@link PlanExercise}: цели дня сплита предлагаются пользователю, когда
 * он начинает тренировку на этот же день.
 */
@Entity
@Table(name = "goals")
public class Goal {

    /** Первичный ключ. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Пользователь, которому принадлежит цель. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Упражнение внутри плана, по которому поставлена цель. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "plan_exercise_id", nullable = false)
    private PlanExercise planExercise;

    /** Целевое количество подходов. */
    @Column(name = "target_sets", nullable = false)
    private Integer targetSets;

    /** Целевое количество повторений в подходе. */
    @Column(name = "target_reps", nullable = false)
    private Integer targetReps;

    /** Целевой рабочий вес в граммах; {@code 0} для упражнений с собственным весом. */
    @Column(name = "weight_grams", nullable = false)
    private Integer weightGrams;

    /** Признак активной (текущей) цели; только одна активная цель на упражнение плана. */
    @Column(name = "is_active", nullable = false)
    private boolean active;

    /** Дата и время, когда цель была действительно выполнена; {@code null}, если ещё не выполнена. */
    @Column(name = "achieved_at")
    private OffsetDateTime achievedAt;

    /** Дата и время создания записи — проставляется базой данных. */
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    /** Только для Hibernate. */
    protected Goal() {
    }

    /**
     * Цель неизменяема: все целевые значения задаются один раз здесь и позже не
     * меняются. Изменение цели снаружи — это закрытие текущей и создание новой,
     * см. {@code GoalService.updateGoal}.
     *
     * @param user         пользователь-владелец
     * @param planExercise упражнение внутри плана
     * @param targetSets   целевое количество подходов
     * @param targetReps   целевое количество повторений в подходе
     * @param weightGrams  целевой рабочий вес в граммах
     */
    public Goal(User user, PlanExercise planExercise,
                 Integer targetSets, Integer targetReps, Integer weightGrams) {
        this.user = user;
        this.planExercise = planExercise;
        this.targetSets = targetSets;
        this.targetReps = targetReps;
        this.weightGrams = weightGrams;
        this.active = true;
    }

    /**
     * Закрывает цель, фиксируя момент достижения. Дата ставится самой сущностью,
     * снаружи произвольную подсунуть нельзя.
     */
    public void markAchieved() {
        this.achievedAt = OffsetDateTime.now();
    }

    /**
     * @return {@code true}, если цель активна (является текущей)
     */
    public boolean isActive() {
        return active;
    }

    /**
     * Деактивирует цель: она перестаёт быть текущей (например, при создании
     * новой цели через замену). Обратной операции нет — цели неизменяемы.
     */
    public void deactivate() {
        this.active = false;
    }

    /**
     * @return первичный ключ цели
     */
    public Long getId() {
        return id;
    }

    /**
     * @param id первичный ключ цели
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * @return пользователь, которому принадлежит цель
     */
    public User getUser() {
        return user;
    }

    /**
     * @return упражнение внутри плана, по которому поставлена цель
     */
    public PlanExercise getPlanExercise() {
        return planExercise;
    }

    /**
     * @return целевое количество подходов
     */
    public Integer getTargetSets() {
        return targetSets;
    }

    /**
     * @return целевое количество повторений в подходе
     */
    public Integer getTargetReps() {
        return targetReps;
    }

    /**
     * @return целевой рабочий вес в граммах
     */
    public Integer getWeightGrams() {
        return weightGrams;
    }

    /**
     * @return дата и время, когда цель была достигнута впервые, либо {@code null}
     */
    public OffsetDateTime getAchievedAt() {
        return achievedAt;
    }

    /**
     * @return дата и время создания записи
     */
    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
