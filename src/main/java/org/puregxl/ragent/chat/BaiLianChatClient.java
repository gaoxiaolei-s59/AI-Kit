package org.puregxl.ragent.chat;

import com.google.gson.JsonObject;
import org.puregxl.ragent.model.ModelProvider;
import org.springframework.stereotype.Service;

@Service
public class BaiLianChatClient extends AbstractOpenAIStyleChatClient {

    @Override
    public String provider() {
        return ModelProvider.BAI_LIAN.getId();
    }

    @Override
    protected void customizeRequestBody(JsonObject payload, ChatRequest request) {
        if (request.getTopK() != null) {
            payload.addProperty("top_k", request.getTopK());
        }
    }

}
