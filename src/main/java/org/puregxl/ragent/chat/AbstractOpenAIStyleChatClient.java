package org.puregxl.ragent.chat;

import lombok.extern.slf4j.Slf4j;
import org.puregxl.ragent.model.ModelTarget;


@Slf4j
public class AbstractOpenAIStyleChatClient implements ChatClient{
    @Override
    public String provider() {
        return "";
    }

    @Override
    public String chat(ChatRequest request, ModelTarget modelTarget) {
        return "";
    }
}
