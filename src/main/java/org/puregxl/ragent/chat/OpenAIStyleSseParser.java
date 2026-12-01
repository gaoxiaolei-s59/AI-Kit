package org.puregxl.ragent.chat;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import okio.BufferedSource;

import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

/** 解析 OpenAI 兼容的聊天 SSE，按事件顺序转发正文片段。 */
final class OpenAIStyleSseParser {

    private final Gson gson;

    OpenAIStyleSseParser(Gson gson) {
        this.gson = gson;
    }

    void parse(BufferedSource source, Consumer<String> onDelta, Runnable checkCancelled) throws IOException {
        StringBuilder data = new StringBuilder();
        boolean hasText = false;
        for (String line; (line = source.readUtf8Line()) != null; ) {
            checkCancelled.run();
            if (line.startsWith("data:")) {
                if (!data.isEmpty()) {
                    data.append('\n');
                }
                data.append(line.startsWith("data: ") ? line.substring(6) : line.substring(5));
                continue;
            }
            if (!line.isEmpty() || data.isEmpty()) {
                continue;
            }

            String event = data.toString();
            data.setLength(0);
            if ("[DONE]".equals(event.trim())) {
                if (!hasText) {
                    throw new IllegalStateException("模型流式响应没有正文");
                }
                return;
            }

            String delta = extractDelta(event);
            if (!delta.isEmpty()) {
                onDelta.accept(delta);
                hasText = true;
            }
        }
        throw new IOException("模型流在收到 [DONE] 前断开");
    }

    private String extractDelta(String event) {
        StreamChunk chunk = gson.fromJson(event, StreamChunk.class);
        if (chunk == null || (chunk.error() != null && !chunk.error().isJsonNull())) {
            throw new IllegalStateException("模型返回了流式错误事件");
        }
        if (chunk.choices() == null || chunk.choices().isEmpty()) {
            return "";
        }
        DeltaChoice choice = chunk.choices().get(0);
        if (choice == null || choice.delta() == null) {
            return "";
        }
        JsonElement content = choice.delta().content();
        return content != null && content.isJsonPrimitive() && content.getAsJsonPrimitive().isString()
                ? content.getAsString() : "";
    }

    private record StreamChunk(List<DeltaChoice> choices, JsonElement error) {
    }

    private record DeltaChoice(Delta delta) {
    }

    private record Delta(JsonElement content) {
    }
}
