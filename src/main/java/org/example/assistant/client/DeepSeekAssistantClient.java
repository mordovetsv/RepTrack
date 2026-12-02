package org.example.assistant.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.example.assistant.api.ChatMessage;
import org.example.assistant.api.ChatRequest;
import org.example.assistant.api.ChatResponse;
import org.example.assistant.api.ChatUsage;
import org.example.assistant.config.AssistantProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

/**
 * Реализация {@link AssistantClient}, выполняющая HTTP-вызов к API DeepSeek
 * {@code POST /chat/completions}. Клиент ничего не знает о домене: принимает
 * готовый {@link ChatRequest} и возвращает {@link ChatResponse}, не добавляя
 * retry, circuit breaker и прочей устойчивости (это отдельный шаг).
 */
@Component
public class DeepSeekAssistantClient implements AssistantClient {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekAssistantClient.class);

    /** Путь к точке создания завершения чата в API DeepSeek. */
    private static final String CHAT_COMPLETIONS_PATH = "/chat/completions";

    private final AssistantProperties properties;
    private final RestClient restClient;

    /**
     * Создаёт клиент и настраивает {@link RestClient} таймаутами из свойств.
     *
     * @param properties настройки подключения к DeepSeek
     */
    public DeepSeekAssistantClient(AssistantProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout((int) properties.connectTimeout().toMillis());
        factory.setReadTimeout((int) properties.readTimeout().toMillis());
        this.restClient = RestClient.builder()
                .baseUrl(properties.baseUrl())
                .requestFactory(factory)
                .build();
    }

    /**
     * Отправляет синхронный запрос к DeepSeek и возвращает ответ модели.
     *
     * @param request сообщения и параметры генерации
     * @return ответ модели
     * @throws IllegalArgumentException если {@code request} равен {@code null}
     * @throws IllegalStateException    если API-ключ не настроен или ответ пуст
     */
    @Override
    public ChatResponse chat(ChatRequest request) {
        if (request == null) {
            // Без запроса нечего отправлять в LLM
            throw new IllegalArgumentException("Request cannot be null");
        }
        if (properties.apiKey() == null || properties.apiKey().isBlank()) {
            // Без ключа API DeepSeek отклонит вызов — падаем сразу и явно
            throw new IllegalStateException("DeepSeek API key is not configured");
        }
        WireRequest body = buildRequest(request);
        WireResponse response = restClient.post()
                .uri(CHAT_COMPLETIONS_PATH)
                .header("Authorization", "Bearer " + properties.apiKey())
                .header("Content-Type", "application/json")
                .body(body)
                .retrieve()
                .body(WireResponse.class);
        log.debug("DeepSeek responded with model {}", response.model());
        return mapToChatResponse(response);
    }

    /**
     * Собирает тело запроса к DeepSeek, подставляя дефолты из свойств, если
     * параметры генерации в запросе не заданы.
     */
    private WireRequest buildRequest(ChatRequest request) {
        List<WireMessage> messages = request.messages().stream()
                .map(this::toWireMessage)
                .toList();
        Double temperature = request.temperature() != null
                ? request.temperature()
                : properties.temperature();
        Integer maxTokens = request.maxTokens() != null
                ? request.maxTokens()
                : properties.maxTokens();
        return new WireRequest(properties.model(), messages, temperature, maxTokens, false);
    }

    /**
     * Преобразует доменное сообщение в формат провода: роль — строчными буквами.
     */
    private WireMessage toWireMessage(ChatMessage message) {
        return new WireMessage(message.role().name().toLowerCase(), message.content());
    }

    /**
     * Преобразует ответ DeepSeek в {@link ChatResponse}; usage берётся только
     * если провайдер его вернул.
     */
    private ChatResponse mapToChatResponse(WireResponse response) {
        if (response.choices() == null || response.choices().isEmpty()) {
            // Пустой выбор означает, что LLM не сгенерировал ни одного ответа
            throw new IllegalStateException("Empty choices in DeepSeek response");
        }
        String content = response.choices().get(0).message().content();
        ChatUsage usage = response.usage() == null ? null : response.usage().toChatUsage();
        return new ChatResponse(content, response.model(), usage);
    }

    /**
     * Тело запроса к API DeepSeek в формате snake_case.
     */
    private record WireRequest(
            String model,
            List<WireMessage> messages,
            Double temperature,
            @JsonProperty("max_tokens") Integer maxTokens,
            boolean stream) {
    }

    /**
     * Сообщение в формате провода: роль и текст. Используется и в запросе, и в
     * ответе (в ответе роль опциональна и игнорируется).
     */
    private record WireMessage(
            String role,
            String content) {
    }

    /**
     * Ответ API DeepSeek: список вариантов, имя модели и расход токенов.
     */
    private record WireResponse(
            List<WireChoice> choices,
            String model,
            WireUsage usage) {
    }

    /**
     * Один вариант ответа: вложенное сообщение модели.
     */
    private record WireChoice(
            WireMessage message) {
    }

    /**
     * Расход токенов в ответе DeepSeek; поля опциональны.
     */
    private record WireUsage(
            @JsonProperty("prompt_tokens") Integer promptTokens,
            @JsonProperty("completion_tokens") Integer completionTokens,
            @JsonProperty("total_tokens") Integer totalTokens) {

        /**
         * Преобразует расход токенов в доменный {@link ChatUsage}.
         */
        private ChatUsage toChatUsage() {
            return new ChatUsage(promptTokens, completionTokens, totalTokens);
        }
    }
}
