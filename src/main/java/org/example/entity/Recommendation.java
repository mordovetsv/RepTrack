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
 * Сгенерированная ИИ рекомендация по тренировкам. Сущность неизменяема: текст
 * фиксируется при создании, время генерации проставляет база данных.
 */
@Entity
@Table(name = "recommendations")
public class Recommendation {

    /** Первичный ключ. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Пользователь, для которого сгенерирована рекомендация. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    /** Текст рекомендации; заголовок и дисклеймер рендерит сервис. */
    @Column(name = "text", nullable = false, columnDefinition = "TEXT")
    private String text;

    /** Момент получения рекомендации — проставляется базой данных. */
    @Column(name = "generated_at", nullable = false, insertable = false, updatable = false)
    private OffsetDateTime generatedAt;

    /** Только для Hibernate. */
    protected Recommendation() {
    }

    /**
     * Создаёт новую рекомендацию.
     *
     * @param user пользователь, для которого сгенерирована рекомендация
     * @param text текст рекомендации
     * @throws IllegalArgumentException если {@code user} равен {@code null} или
     *                                  {@code text} равен {@code null} либо пуст
     */
    public Recommendation(User user, String text) {
        if (user == null) {
            // Рекомендация всегда принадлежит пользователю
            throw new IllegalArgumentException("User cannot be null");
        }
        if (text == null || text.isBlank()) {
            // Пустая рекомендация бесполезна
            throw new IllegalArgumentException("Text cannot be blank");
        }
        this.user = user;
        this.text = text;
    }

    /**
     * @return первичный ключ рекомендации
     */
    public Long getId() {
        return id;
    }

    /**
     * @param id первичный ключ рекомендации
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * @return пользователь, для которого сгенерирована рекомендация
     */
    public User getUser() {
        return user;
    }

    /**
     * @return текст рекомендации
     */
    public String getText() {
        return text;
    }

    /**
     * @return момент получения рекомендации
     */
    public OffsetDateTime getGeneratedAt() {
        return generatedAt;
    }
}
