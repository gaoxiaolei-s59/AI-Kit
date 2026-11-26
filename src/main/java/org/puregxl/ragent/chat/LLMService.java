package org.puregxl.ragent.chat;

import java.util.List;

public interface LLMService {

    String doChat(String modelId, ChatRequest messages);

    String doChat(ChatRequest messages);

    default String doChat(String content) {
        ChatRequest chatRequest = ChatRequest.builder()
                .messages(List.of(ChatMessages.user(content)))
                .build();
        return doChat(chatRequest);
    }

}
