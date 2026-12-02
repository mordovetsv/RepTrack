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
 * Один фактически выполненный подход в рамках тренировки. Замаплен на
 * таблицу {@code sets}; класс назван {@code WorkoutSet}, чтобы не
 * конфликтовать с {@link java.util.Set}.
 */
@Entity
@Table(name = "sets")
public class WorkoutSet {

    /** Первичный ключ. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Тренировка, в рамках которой выполнен подход. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "session_id", nullable = false)
    private WorkoutSession session;

    /** Цель, к которой относится подход. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "goal_id", nullable = false)
    private Goal goal;

    /** Порядковый номер подхода в рамках тренировки и цели. */
    @Column(name = "set_number", nullable = false)
    private Integer setNumber;

    /** Фактическое количество выполненных повторений. */
    @Column(name = "reps_done", nullable = false)
    private Integer repsDone;

    /** Фактический рабочий вес в граммах — копируется из цели при логировании. */
    @Column(name = "weight_grams", nullable = false)
    private Integer weightGrams;

    /** Дата и время создания записи — проставляется базой данных. */
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    /** Только для Hibernate. */
    protected WorkoutSet() {
    }

    /**
     * Из всего подхода меняться потом может только количество повторений
     * (исправление ошибки ввода, см. {@code WorkoutSetService.updateSet}).
     * Остальное фиксируется в момент логирования: номер подхода считает сервис,
     * вес копируется из цели.
     *
     * @param session     тренировка, в рамках которой выполнен подход
     * @param goal        цель, к которой относится подход
     * @param setNumber   порядковый номер подхода
     * @param repsDone    фактическое количество выполненных повторений
     * @param weightGrams фактический рабочий вес в граммах
     */
    public WorkoutSet(WorkoutSession session, Goal goal,
                       Integer setNumber, Integer repsDone, Integer weightGrams) {
        this.session = session;
        this.goal = goal;
        this.setNumber = setNumber;
        this.repsDone = repsDone;
        this.weightGrams = weightGrams;
    }

    /**
     * @return первичный ключ подхода
     */
    public Long getId() {
        return id;
    }

    /**
     * @param id первичный ключ подхода
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * @return тренировка, в рамках которой выполнен подход
     */
    public WorkoutSession getSession() {
        return session;
    }

    /**
     * @return цель, к которой относится подход
     */
    public Goal getGoal() {
        return goal;
    }

    /**
     * @return порядковый номер подхода
     */
    public Integer getSetNumber() {
        return setNumber;
    }

    /**
     * @return фактическое количество выполненных повторений
     */
    public Integer getRepsDone() {
        return repsDone;
    }

    /**
     * @param repsDone фактическое количество выполненных повторений
     */
    public void setRepsDone(Integer repsDone) {
        this.repsDone = repsDone;
    }

    /**
     * @return фактический рабочий вес в граммах
     */
    public Integer getWeightGrams() {
        return weightGrams;
    }


    /**
     * @return дата и время создания записи
     */
    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
