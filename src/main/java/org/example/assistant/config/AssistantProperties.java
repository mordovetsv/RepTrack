package org.example.assistant.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Настройки подключения к DeepSeek, читаются из секции {@code assistant.deepseek}
 * файла конфигурации. Значения по умолчанию заданы в {@code application.yml}.
 *
 * @param baseUrl        базовый URL API DeepSeek
 * @param apiKey         ключ API; пустая строка означает «не настроен»
 * @param model          имя модели, используемой по умолчанию
 * @param connectTimeout таймаут установки соединения
 * @param readTimeout    таймаут ожидания ответа
 * @param temperature    температура генерации по умолчанию
 * @param maxTokens      максимум токенов ответа по умолчанию
 */
@ConfigurationProperties(prefix = "assistant.deepseek")
public record AssistantProperties(
        String baseUrl, String apiKey, String model,
        Duration connectTimeout, Duration readTimeout,
        Double temperature, Integer maxTokens) {

    /**
     * Проверяет обязательные настройки: адрес API и имя модели не могут быть пустыми.
     */
    public AssistantProperties {
        if (baseUrl == null || baseUrl.isBlank()) {
            // Без адреса API невозможно построить HTTP-клиент
            throw new IllegalArgumentException("baseUrl cannot be blank");
        }
        if (model == null || model.isBlank()) {
            // Без имени модели не собрать тело запроса к LLM
            throw new IllegalArgumentException("model cannot be blank");
        }
    }
}
