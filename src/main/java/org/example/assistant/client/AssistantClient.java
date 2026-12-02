package org.example.assistant.client;

import org.example.assistant.api.ChatRequest;
import org.example.assistant.api.ChatResponse;

/**
 * Порт доступа к LLM. Ассистент не знает домен: получает сообщения и
 * возвращает текст ответа. Реализация может быть локальной (в монолите) или
 * HTTP (после выделения ассистента в отдельный сервис).
 */
public interface AssistantClient {

    /**
     * Выполняет синхронный запрос к LLM.
     *
     * @param request сообщения и параметры генерации
     * @return ответ модели
     * @throws IllegalArgumentException если {@code request} равен {@code null}
     */
    ChatResponse chat(ChatRequest request);
}
