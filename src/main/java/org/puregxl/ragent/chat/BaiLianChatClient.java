package org.puregxl.ragent.chat;

import kotlin.jvm.internal.Ref;
import lombok.RequiredArgsConstructor;
import org.puregxl.ragent.model.ModelProvider;
import org.puregxl.ragent.model.ModelTarget;
import org.puregxl.ragent.model.ModelTargetProvider;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BaiLianChatClient implements ChatClient{

    private ModelTargetProvider modelTargetProvider;

    @Override
    public String provider() {
        return ModelProvider.BAI_LIAN.getId();
    }

    @Override
    public String chat(ChatRequest request, ModelTarget modelTarget){
        return "";
    }

}
