package org.puregxl.ragent.chat;

import org.puregxl.ragent.model.ModelTarget;

public interface ChatClient {
    String provider();

    String chat(ChatRequest request, ModelTarget modelTarget);
}
