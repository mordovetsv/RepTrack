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

import java.time.OffsetDateTime;

/**
 * Программа тренировок целиком (например, «Push Pull Legs») — глобальная
 * (доступна всем пользователям) или кастомная (создана конкретным
 * пользователем). Состоит из упражнений, распределённых по дням недели —
 * см. {@link PlanExercise}.
 */
@Entity
@Table(name = "training_plans")
public class TrainingPlan {

    /** Первичный ключ. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Название плана. */
    @Column(name = "name", nullable = false, length = 100)
    private String name;

    /** Пользователь-владелец кастомного плана; для глобальных планов — {@code null}. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    /** Признак того, что план кастомный (создан пользователем), а не глобальный. */
    @Column(name = "is_custom", nullable = false)
    private boolean custom;

    /** Дата и время создания записи — проставляется базой данных. */
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    /**
     * @return первичный ключ плана
     */
    public Long getId() {
        return id;
    }

    /**
     * @param id первичный ключ плана
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * @return название плана
     */
    public String getName() {
        return name;
    }

    /**
     * @param name название плана
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * @return пользователь-владелец кастомного плана, либо {@code null} для глобального
     */
    public User getUser() {
        return user;
    }

    /**
     * @param user пользователь-владелец кастомного плана
     */
    public void setUser(User user) {
        this.user = user;
    }

    /**
     * @return {@code true}, если план кастомный
     */
    public boolean isCustom() {
        return custom;
    }

    /**
     * @param custom признак кастомного плана
     */
    public void setCustom(boolean custom) {
        this.custom = custom;
    }

    /**
     * @return дата и время создания записи
     */
    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
