package codes.limingjing.aichatdemo.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.StreamingChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;
import dev.langchain4j.model.chat.response.StreamingChatResponseHandler;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.mongodb.core.MongoTemplate;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class OpenCodeGoConfigTest {

    @Test
    void goProfileSendsDeepSeekRequestWithRequiredSessionHeader() throws Exception {
        var requestBody = new AtomicReference<String>();
        var sessionHeader = new AtomicReference<String>();
        var authorization = new AtomicReference<String>();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/openai/v1/chat/completions", exchange -> {
            sessionHeader.set(exchange.getRequestHeaders().getFirst("x-opencode-session"));
            authorization.set(exchange.getRequestHeaders().getFirst("Authorization"));
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            boolean streaming = new ObjectMapper().readTree(requestBody.get()).path("stream").asBoolean();
            byte[] response = (streaming ? """
                    data: {"choices":[{"delta":{"content":"pong"},"finish_reason":"stop"}]}

                    data: [DONE]

                    """ : """
                    {"choices":[{"message":{"role":"assistant","content":"pong"},"finish_reason":"stop"}]}
                    """).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", streaming ? "text/event-stream" : "application/json");
            exchange.sendResponseHeaders(200, response.length);
            try (var output = exchange.getResponseBody()) {
                output.write(response);
            }
        });
        server.start();
        try {
            new ApplicationContextRunner()
                    .withInitializer(new ConfigDataApplicationContextInitializer())
                    .withSystemProperties("langchain4j.http.clientBuilderFactory="
                            + "dev.langchain4j.http.client.jdk.JdkHttpClientBuilderFactory")
                    .withUserConfiguration(SeparateChatAssistantConfig.class)
                    .withBean(MongoChatMemoryStore.class, () -> mock(MongoChatMemoryStore.class))
                    .withBean(MongoTemplate.class, () -> mock(MongoTemplate.class))
                    .withPropertyValues("spring.profiles.active=opencode-go",
                            "OPENCODE_GO_API_KEY=test-key",
                            "langchain4j.open-ai.chat-model.log-requests=false",
                            "langchain4j.open-ai.chat-model.log-responses=false",
                            "langchain4j.open-ai.chat-model.base-url=http://127.0.0.1:"
                                    + server.getAddress().getPort() + "/openai/v1")
                    .run(context -> {
                        assertThat(context).hasNotFailed();
                        var model = context.getBean("reflectionChatModel", ChatModel.class);
                        assertThat(model.chat("ping")).isEqualTo("pong");
                        assertThat(sessionHeader.get()).startsWith("ses_");
                        assertThat(authorization.get()).isEqualTo("Bearer test-key");
                        var body = new ObjectMapper().readTree(requestBody.get());
                        assertThat(body.path("model").asText()).isEqualTo("deepseek-v4.1-flash");
                        assertThat(body.at("/thinking/type").asText()).isEqualTo("disabled");

                        String session = sessionHeader.get();
                        var result = new CompletableFuture<String>();
                        context.getBean(StreamingChatModel.class).chat("ping", new StreamingChatResponseHandler() {
                            @Override
                            public void onPartialResponse(String partialResponse) {
                            }

                            @Override
                            public void onCompleteResponse(ChatResponse response) {
                                result.complete(response.aiMessage().text());
                            }

                            @Override
                            public void onError(Throwable error) {
                                result.completeExceptionally(error);
                            }
                        });
                        assertThat(result.get(5, TimeUnit.SECONDS)).isEqualTo("pong");
                        assertThat(sessionHeader.get()).isEqualTo(session);
                        assertThat(authorization.get()).isEqualTo("Bearer test-key");
                        var streamingBody = new ObjectMapper().readTree(requestBody.get());
                        assertThat(streamingBody.path("model").asText()).isEqualTo("deepseek-v4.1-flash");
                        assertThat(streamingBody.at("/thinking/type").asText()).isEqualTo("disabled");
                    });
        } finally {
            server.stop(0);
        }
    }
}
