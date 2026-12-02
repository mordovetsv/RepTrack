package org.example.dto;

import java.time.LocalDate;

/**
 * Один фактически выполненный подход в истории цели. Вес — в граммах.
 *
 * @param date       дата выполнения подхода
 * @param setNumber  порядковый номер подхода
 * @param repsDone   фактическое количество выполненных повторений
 * @param weightGrams фактический рабочий вес в граммах
 */
public record SetHistory(LocalDate date, Integer setNumber, Integer repsDone, Integer weightGrams) {

    /**
     * Проверяет обязательность полей и допустимость значений подхода.
     *
     * @throws IllegalArgumentException если {@code date}, {@code setNumber}, {@code repsDone}
     *                                  или {@code weightGrams} равен {@code null}; если
     *                                  {@code setNumber} не положителен; если
     *                                  {@code repsDone}/{@code weightGrams} отрицательны
     */
    public SetHistory {
        if (date == null) {
            // Дата нужна, чтобы строить хронологию прогресса
            throw new IllegalArgumentException("Date cannot be null");
        }
        if (setNumber == null || setNumber <= 0) {
            // Номер подхода считается с единицы
            throw new IllegalArgumentException("Set number must be positive");
        }
        if (repsDone == null || repsDone < 0) {
            // Отрицательное число повторений невозможно; 0 — подход не выполнен
            throw new IllegalArgumentException("Reps done cannot be negative");
        }
        if (weightGrams == null || weightGrams < 0) {
            // Отрицательный вес невозможен; 0 допустим для упражнений с собственным весом
            throw new IllegalArgumentException("Weight cannot be negative");
        }
    }
}
