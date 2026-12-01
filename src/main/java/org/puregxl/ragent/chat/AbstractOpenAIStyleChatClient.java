package org.puregxl.ragent.chat;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import okhttp3.Call;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import org.puregxl.ragent.config.AIModelProperties;
import org.puregxl.ragent.model.ModelTarget;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public abstract class AbstractOpenAIStyleChatClient implements ChatClient {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");
    private static final Gson GSON = new Gson();
    private static final OpenAIStyleSseParser SSE_PARSER = new OpenAIStyleSseParser(GSON);
    private static final OkHttpClient HTTP_CLIENT = new OkHttpClient.Builder()
            .readTimeout(60, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .build();
    private static final OkHttpClient STREAM_CLIENT = HTTP_CLIENT.newBuilder()
            .callTimeout(0, TimeUnit.SECONDS)
            .build();

    @Override
    public String chat(ChatRequest request, ModelTarget target) {
        Request httpRequest = buildRequest(request, target, false);
        String label = provider() + " / " + target.getModelCandidate().getModel();
        try (Response response = HTTP_CLIENT.newCall(httpRequest).execute()) {
            requireSuccessful(response, label);
            return extractContent(response.body().string(), label);
        } catch (IOException exception) {
            throw new UncheckedIOException(label + " 聊天请求的网络读写失败", exception);
        }
    }

    @Override
    public void streamChat(ChatRequest request, ModelTarget target, Consumer<String> onDelta,
                           StreamCancellation cancellation) {
        cancellation.checkCancelled();
        Request httpRequest = buildRequest(request, target, true);
        String label = provider() + " / " + target.getModelCandidate().getModel();
        Call call = STREAM_CLIENT.newCall(httpRequest);
        cancellation.attach(call);
        try (Response response = call.execute()) {
            requireSuccessful(response, label);
            SSE_PARSER.parse(response.body().source(), onDelta, cancellation::checkCancelled);
        } catch (IOException exception) {
            cancellation.checkCancelled();
            throw new UncheckedIOException(label + " 流式响应的网络读写失败", exception);
        } finally {
            cancellation.detach(call);
        }
    }

    private Request buildRequest(ChatRequest request, ModelTarget target, boolean stream) {
        AIModelProperties.ModelCandidate candidate = target.getModelCandidate();
        AIModelProperties.ProviderConfig providerConfig = target.getProviderConfig();
        if (candidate == null || candidate.getModel() == null || candidate.getModel().isBlank()) {
            throw new IllegalArgumentException("缺少聊天模型名称");
        }
        if (providerConfig == null) {
            throw new IllegalArgumentException("缺少聊天提供商配置: " + provider());
        }

        JsonObject payload = buildPayload(request, candidate.getModel(), stream);
        Request.Builder httpRequest = new Request.Builder()
                .url(resolveChatUrl(candidate, providerConfig))
                .post(RequestBody.create(GSON.toJson(payload), JSON));
        if (stream) {
            httpRequest.header("Accept", "text/event-stream");
        }
        String apiKey = providerConfig.getApiKey();
        if (apiKey != null && !apiKey.isBlank()) {
            httpRequest.header("Authorization", "Bearer " + apiKey);
        }

        return httpRequest.build();
    }

    private void requireSuccessful(Response response, String label) {
        if (!response.isSuccessful()) {
            throw new IllegalStateException(label + " 聊天请求失败，HTTP " + response.code());
        }
    }

    /**
     * 供子类添加提供商支持的请求字段。
     */
    protected void customizeRequestBody(JsonObject payload, ChatRequest request) {
    }

    private JsonObject buildPayload(ChatRequest request, String model, boolean stream) {
        List<ChatMessages> history = request.getMessages();
        if (history == null || history.isEmpty()) {
            throw new IllegalArgumentException("聊天消息不能为空");
        }

        JsonArray messages = new JsonArray();
        for (ChatMessages item : history) {
            if (item == null || item.getRole() == null || item.getContent() == null) {
                throw new IllegalArgumentException("每条聊天消息都需要角色和正文");
            }
            JsonObject message = new JsonObject();
            message.addProperty("role", item.getRole().name().toLowerCase(Locale.ROOT));
            message.addProperty("content", item.getContent());
            messages.add(message);
        }

        JsonObject payload = new JsonObject();
        payload.addProperty("model", model);
        payload.add("messages", messages);
        payload.addProperty("stream", stream);
        if (request.getTemperature() != null) {
            payload.addProperty("temperature", request.getTemperature());
        }
        if (request.getTopP() != null) {
            payload.addProperty("top_p", request.getTopP());
        }
        if (request.getMaxTokens() != null) {
            payload.addProperty("max_tokens", request.getMaxTokens());
        }
        customizeRequestBody(payload, request);
        return payload;
    }

    private HttpUrl resolveChatUrl(AIModelProperties.ModelCandidate candidate,
                                   AIModelProperties.ProviderConfig providerConfig) {
        String url = candidate.getUrl();
        if (url == null || url.isBlank()) {
            String baseUrl = providerConfig.getUrl();
            String endpoint = providerConfig.getEndpoints() == null
                    ? null : providerConfig.getEndpoints().get("chat");
            if (baseUrl == null || baseUrl.isBlank() || endpoint == null || endpoint.isBlank()) {
                throw new IllegalArgumentException("缺少聊天地址或 chat 端点: " + provider());
            }
            url = baseUrl.replaceFirst("/+$", "") + "/" + endpoint.replaceFirst("^/+", "");
        }

        HttpUrl parsed = HttpUrl.parse(url);
        if (parsed == null) {
            throw new IllegalArgumentException("聊天地址必须是有效的 HTTP 或 HTTPS URL: " + provider());
        }
        return parsed;
    }

    private String extractContent(String body, String label) {
        ChatCompletion completion;
        try {
            completion = GSON.fromJson(body, ChatCompletion.class);
        } catch (JsonParseException exception) {
            throw new IllegalStateException(label + " 返回了无效的聊天响应 JSON", exception);
        }

        if (completion != null && completion.choices() != null && !completion.choices().isEmpty()) {
            Choice choice = completion.choices().get(0);
            if (choice != null && choice.message() != null) {
                JsonElement content = choice.message().content();
                if (content != null && content.isJsonPrimitive() && content.getAsJsonPrimitive().isString()) {
                    String text = content.getAsString();
                    if (!text.isBlank()) {
                        return text;
                    }
                }
            }
        }
        throw new IllegalStateException(label + " 响应中缺少有效的 choices[0].message.content");
    }

    private record ChatCompletion(List<Choice> choices) {
    }

    private record Choice(Message message) {
    }

    private record Message(JsonElement content) {
    }
}
