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
 * Один замер веса тела пользователя. Несколько замеров в день разрешены —
 * полная история изменений веса пользователя — это набор таких записей;
 * «текущий» вес определяется как запись с максимальным {@link #getCreatedAt()}.
 */
@Entity
@Table(name = "body_weight_log")
public class BodyWeightMeasurement {

    /** Первичный ключ. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Пользователь, которому принадлежит замер веса. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Вес тела в граммах. */
    @Column(name = "weight_grams", nullable = false)
    private Integer weightGrams;

    /** Момент замера — проставляется базой данных, несколько замеров в день разрешены. */
    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    /**
     * @return первичный ключ замера
     */
    public Long getId() {
        return id;
    }

    /**
     * @param id первичный ключ замера
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * @return пользователь, которому принадлежит замер веса
     */
    public User getUser() {
        return user;
    }

    /**
     * @param user пользователь, которому принадлежит замер веса
     */
    public void setUser(User user) {
        this.user = user;
    }

    /**
     * @return вес тела в граммах
     */
    public Integer getWeightGrams() {
        return weightGrams;
    }

    /**
     * @param weightGrams вес тела в граммах
     */
    public void setWeightGrams(Integer weightGrams) {
        this.weightGrams = weightGrams;
    }

    /**
     * @return момент замера
     */
    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
