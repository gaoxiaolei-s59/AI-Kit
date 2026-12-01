package org.puregxl.ragent.chat;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.puregxl.ragent.config.AIModelProperties;
import org.puregxl.ragent.model.ModelTarget;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AbstractOpenAIStyleChatClientTest {

    private HttpServer server;
    private final ChatClient client = new BaiLianChatClient();
    private final ChatRequest request = ChatRequest.builder()
            .messages(List.of(ChatMessages.system("用中文回答"), ChatMessages.user("你好")))
            .temperature(0.2)
            .topP(0.9)
            .topK(20)
            .maxTokens(128)
            .build();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void sendsConfiguredRequestAndReturnsReply() {
        var received = respond("/compatible-mode/v1/chat/completions", 200,
                """
                {"choices":[{"message":{"role":"assistant","content":"你好！"}}]}
                """);

        assertThat(client.chat(request, target())).isEqualTo("你好！");

        ReceivedRequest sent = received.get();
        assertThat(sent.method()).isEqualTo("POST");
        assertThat(sent.contentType()).startsWith("application/json");
        assertThat(sent.authorization()).isEqualTo("Bearer test-key");
        JsonObject json = sent.body();
        assertThat(json.get("model").getAsString()).isEqualTo("qwen-plus-latest");
        assertThat(json.get("stream").getAsBoolean()).isFalse();
        assertThat(json.get("temperature").getAsDouble()).isEqualTo(0.2);
        assertThat(json.get("top_p").getAsDouble()).isEqualTo(0.9);
        assertThat(json.get("top_k").getAsInt()).isEqualTo(20);
        assertThat(json.get("max_tokens").getAsInt()).isEqualTo(128);
        assertThat(json.getAsJsonArray("messages")).containsExactly(
                JsonParser.parseString("""
                        {"role":"system","content":"用中文回答"}
                        """),
                JsonParser.parseString("""
                        {"role":"user","content":"你好"}
                        """));
    }

    @Test
    void usesCandidateUrlAndReportsHttpFailure() {
        respond("/override", 429, """
                {"error":{"message":"rate limited"}}
                """);
        ModelTarget target = target();
        target.getModelCandidate().setUrl(baseUrl() + "/override");

        assertThatThrownBy(() -> client.chat(request, target))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("HTTP 429");
    }

    @Test
    void rejectsSuccessfulResponsesWithoutText() {
        respond("/compatible-mode/v1/chat/completions", 200, """
                {"choices":[{"message":{"content":null}}]}
                """);

        assertThatThrownBy(() -> client.chat(request, target()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("choices[0].message.content");
    }

    @Test
    void streamsTextFragmentsThroughTheChatClientInterface() {
        var received = respond("/compatible-mode/v1/chat/completions", 200, "text/event-stream", """
                data: {"choices":[{"delta":{"content":"你好"}}]}

                data: {"choices":[]}

                data: {"choices":[{"delta":{"content":" \\n世界"}}]}

                data: [DONE]

                """);
        var fragments = new ArrayList<String>();

        client.streamChat(request, target(), fragments::add, new StreamCancellation());

        assertThat(fragments).containsExactly("你好", " \n世界");
        assertThat(received.get().body().get("stream").getAsBoolean()).isTrue();
    }

    @Test
    void cancelsAStreamWhileItWaitsForTheNextFragment() throws Exception {
        var receivedFirstFragment = new CountDownLatch(1);
        var releaseUpstream = new CountDownLatch(1);
        server.createContext("/compatible-mode/v1/chat/completions", exchange -> {
            try (exchange) {
                exchange.getRequestBody().readAllBytes();
                exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
                exchange.sendResponseHeaders(200, 0);
                exchange.getResponseBody().write("""
                        data: {"choices":[{"delta":{"content":"第一段"}}]}

                        """.getBytes(StandardCharsets.UTF_8));
                exchange.getResponseBody().flush();
                releaseUpstream.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        });

        var cancellation = new StreamCancellation();
        var worker = Executors.newSingleThreadExecutor();
        try {
            var stream = worker.submit(() -> client.streamChat(request, target(),
                    fragment -> receivedFirstFragment.countDown(), cancellation));
            assertThat(receivedFirstFragment.await(3, TimeUnit.SECONDS)).isTrue();
            cancellation.cancel();
            assertThatThrownBy(() -> stream.get(2, TimeUnit.SECONDS))
                    .hasCauseInstanceOf(CancellationException.class);
        } finally {
            releaseUpstream.countDown();
            worker.shutdownNow();
        }
    }

    private ModelTarget target() {
        var provider = new AIModelProperties.ProviderConfig();
        provider.setUrl(baseUrl() + "/");
        provider.setApiKey("test-key");
        provider.getEndpoints().put("chat", "/compatible-mode/v1/chat/completions");
        var candidate = new AIModelProperties.ModelCandidate();
        candidate.setModel("qwen-plus-latest");
        return new ModelTarget("qwen-plus", candidate, provider);
    }

    private String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    private AtomicReference<ReceivedRequest> respond(String path, int status, String body) {
        return respond(path, status, "application/json; charset=utf-8", body);
    }

    private AtomicReference<ReceivedRequest> respond(String path, int status, String contentType, String body) {
        var captured = new AtomicReference<ReceivedRequest>();
        server.createContext(path, exchange -> {
            try (exchange) {
                String requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                captured.set(new ReceivedRequest(exchange.getRequestMethod(),
                        exchange.getRequestHeaders().getFirst("Content-Type"),
                        exchange.getRequestHeaders().getFirst("Authorization"),
                        JsonParser.parseString(requestBody).getAsJsonObject()));
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", contentType);
                exchange.sendResponseHeaders(status, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        return captured;
    }

    private record ReceivedRequest(String method, String contentType, String authorization, JsonObject body) {}
}
