package org.example.assistant.client;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.example.assistant.api.ChatMessage;
import org.example.assistant.api.ChatRequest;
import org.example.assistant.api.ChatResponse;
import org.example.assistant.api.ChatRole;
import org.example.assistant.config.AssistantProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.configureFor;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Контрактные тесты {@link DeepSeekAssistantClient} через WireMock: проверяют
 * форму запроса (роли, snake_case-поля), разбор ответа и поведение при ошибках.
 */
class DeepSeekAssistantClientTest {

    private static final String API_KEY = "test-key";
    private static final String MODEL = "deepseek-chat";

    private WireMockServer server;
    private DeepSeekAssistantClient client;

    @BeforeEach
    void setUp() {
        server = new WireMockServer(WireMockConfiguration.options()
                .bindAddress("127.0.0.1")
                .dynamicPort());
        server.start();
        // Указываем статическому DSL адрес сервера — иначе он бьёт в дефолтный порт
        configureFor("127.0.0.1", server.port());
        client = new DeepSeekAssistantClient(properties(server.port(), API_KEY));
    }

    @AfterEach
    void tearDown() {
        server.stop();
    }

    @Test
    void chat_mapsContentModelAndUsageFromResponse() {
        stubFor(post(urlEqualTo("/chat/completions"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "choices": [ { "message": { "content": "Подними вес на 5%" } } ],
                                  "model": "deepseek-chat",
                                  "usage": { "prompt_tokens": 11, "completion_tokens": 22, "total_tokens": 33 }
                                }
                                """)));

        ChatResponse response = client.chat(
                new ChatRequest(List.of(new ChatMessage(ChatRole.USER, "контекст")), 0.2, 400));

        assertThat(response.content()).isEqualTo("Подними вес на 5%");
        assertThat(response.model()).isEqualTo("deepseek-chat");
        assertThat(response.usage()).isNotNull();
        assertThat(response.usage().promptTokens()).isEqualTo(11);
        assertThat(response.usage().completionTokens()).isEqualTo(22);
        assertThat(response.usage().totalTokens()).isEqualTo(33);
    }

    @Test
    void chat_sendsRoleInLowerCase() {
        // Stub ожидает роль system — при неверном маппинге роли вызов не совпадёт и тест упадёт
        stubFor(post(urlEqualTo("/chat/completions"))
                .withRequestBody(matchingJsonPath("$.messages[0].role", equalTo("system")))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "choices": [ { "message": { "content": "ok" } } ],
                                  "model": "deepseek-chat"
                                }
                                """)));

        ChatResponse response = client.chat(
                new ChatRequest(List.of(new ChatMessage(ChatRole.SYSTEM, "инструкция")), null, null));

        assertThat(response.content()).isEqualTo("ok");
    }

    @Test
    void chat_sendsBearerAuthorizationHeader() {
        // Без заголовка Authorization DeepSeek отклонит запрос — проверяем, что ключ уходит
        stubFor(post(urlEqualTo("/chat/completions"))
                .withHeader("Authorization", equalTo("Bearer " + API_KEY))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "choices": [ { "message": { "content": "ok" } } ],
                                  "model": "deepseek-chat"
                                }
                                """)));

        ChatResponse response = client.chat(
                new ChatRequest(List.of(new ChatMessage(ChatRole.USER, "контекст")), null, null));

        assertThat(response.content()).isEqualTo("ok");
    }

    @Test
    void chat_returnsNullUsageWhenAbsentInResponse() {
        stubFor(post(urlEqualTo("/chat/completions"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                { "choices": [ { "message": { "content": "ok" } } ], "model": "deepseek-chat" }
                                """)));

        ChatResponse response = client.chat(
                new ChatRequest(List.of(new ChatMessage(ChatRole.USER, "контекст")), null, null));

        assertThat(response.usage()).isNull();
    }

    @Test
    void chat_throwsWhenServerReturns5xx() {
        stubFor(post(urlEqualTo("/chat/completions"))
                .willReturn(aResponse().withStatus(500)));

        assertThatThrownBy(() -> client.chat(
                new ChatRequest(List.of(new ChatMessage(ChatRole.USER, "контекст")), null, null)))
                .isInstanceOf(RestClientResponseException.class);
    }

    @Test
    void chat_throwsWhenResponseHasEmptyChoices() {
        stubFor(post(urlEqualTo("/chat/completions"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                { "choices": [], "model": "deepseek-chat" }
                                """)));

        assertThatThrownBy(() -> client.chat(
                new ChatRequest(List.of(new ChatMessage(ChatRole.USER, "контекст")), null, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Empty choices in DeepSeek response");
    }

    @Test
    void chat_throwsWhenApiKeyIsNotConfigured() {
        DeepSeekAssistantClient clientWithoutKey =
                new DeepSeekAssistantClient(properties(server.port(), ""));

        assertThatThrownBy(() -> clientWithoutKey.chat(
                new ChatRequest(List.of(new ChatMessage(ChatRole.USER, "контекст")), null, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("DeepSeek API key is not configured");
    }

    @Test
    void chat_throwsWhenRequestIsNull() {
        assertThatThrownBy(() -> client.chat(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    /**
     * Собирает свойства клиента под адрес локального WireMock-сервера.
     */
    private static AssistantProperties properties(int port, String apiKey) {
        return new AssistantProperties(
                "http://localhost:" + port,
                apiKey,
                MODEL,
                Duration.ofSeconds(5),
                Duration.ofSeconds(5),
                0.2,
                400);
    }
}
