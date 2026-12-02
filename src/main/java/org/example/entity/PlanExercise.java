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
import org.example.entity.enums.DayOfWeek;

/**
 * Упражнение внутри тренировочного плана, привязанное к дню недели.
 * Несёт дефолтную схему подходов/повторений ({@code defaultTargetSets}/
 * {@code defaultTargetReps}), из которой создаётся первая {@link Goal}
 * пользователя по этому упражнению — вес в дефолтную схему не входит,
 * он сугубо индивидуален и запрашивается у пользователя явно. Дальнейший
 * прогресс (веса, повторения) персонален и хранится отдельно в {@link Goal}.
 */
@Entity
@Table(name = "plan_exercises")
public class PlanExercise {

    /** Первичный ключ. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** План, которому принадлежит эта запись. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "training_plan_id", nullable = false)
    private TrainingPlan trainingPlan;

    /** Упражнение. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exercise_id", nullable = false)
    private Exercise exercise;

    /** День недельного сплита, в который выполняется упражнение. */
    @Column(name = "day_of_week_id", nullable = false)
    private DayOfWeek dayOfWeek;

    /** Дефолтное количество подходов, из которого создаётся первая цель пользователя. */
    @Column(name = "default_target_sets", nullable = false)
    private Integer defaultTargetSets;

    /** Дефолтное количество повторений в подходе, из которого создаётся первая цель пользователя. */
    @Column(name = "default_target_reps", nullable = false)
    private Integer defaultTargetReps;

    /** Только для Hibernate. */
    protected PlanExercise() {
    }

    /**
     * Состав плана после создания записи не меняется: упражнение, день и
     * дефолтная схема задаются один раз здесь.
     *
     * @param trainingPlan      план, которому принадлежит запись
     * @param exercise          упражнение
     * @param dayOfWeek         день недельного сплита
     * @param defaultTargetSets дефолтное количество подходов
     * @param defaultTargetReps дефолтное количество повторений в подходе
     */
    public PlanExercise(TrainingPlan trainingPlan, Exercise exercise, DayOfWeek dayOfWeek,
                         Integer defaultTargetSets, Integer defaultTargetReps) {
        this.trainingPlan = trainingPlan;
        this.exercise = exercise;
        this.dayOfWeek = dayOfWeek;
        this.defaultTargetSets = defaultTargetSets;
        this.defaultTargetReps = defaultTargetReps;
    }

    /**
     * @return первичный ключ записи
     */
    public Long getId() {
        return id;
    }

    /**
     * @param id первичный ключ записи
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * @return план, которому принадлежит эта запись
     */
    public TrainingPlan getTrainingPlan() {
        return trainingPlan;
    }

    /**
     * @return упражнение
     */
    public Exercise getExercise() {
        return exercise;
    }

    /**
     * @return день недельного сплита, в который выполняется упражнение
     */
    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    /**
     * @return дефолтное количество подходов
     */
    public Integer getDefaultTargetSets() {
        return defaultTargetSets;
    }

    /**
     * @return дефолтное количество повторений в подходе
     */
    public Integer getDefaultTargetReps() {
        return defaultTargetReps;
    }
}
