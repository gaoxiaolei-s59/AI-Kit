package org.puregxl.ragent.chat;

import org.puregxl.ragent.model.ModelTarget;

import java.util.function.Consumer;

public interface ChatClient {
    String provider();

    String chat(ChatRequest request, ModelTarget modelTarget);

    /**
     * 在调用线程逐段读取回复，可从另一线程通过 cancellation.cancel() 取消请求。
     */
    default void streamChat(ChatRequest request, ModelTarget target, Consumer<String> onDelta,
                            StreamCancellation cancellation) {
        throw new UnsupportedOperationException("该聊天客户端尚未实现流式输出");
    }
}
