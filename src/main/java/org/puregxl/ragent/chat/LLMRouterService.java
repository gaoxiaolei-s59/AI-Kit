package org.puregxl.ragent.chat;

import lombok.RequiredArgsConstructor;
import org.puregxl.ragent.model.ModelProvider;
import org.puregxl.ragent.model.ModelTarget;
import org.puregxl.ragent.model.ModelTargetProvider;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LLMRouterService implements LLMService {

    private final ModelTargetProvider modelTargetProvider;

    private final List<ChatClient> chatClients;



    /**
     * 根据聊天候选模型 ID 或提供商 ID 路由请求。
     */
    @Override
    public String doChat(String modelId, ChatRequest request) {
        if (modelId == null || modelId.isBlank()) {
            throw new IllegalArgumentException("模型 ID 不能为空");
        }

        ModelTarget target = modelTargetProvider.findChatCandidate(modelId)
                .orElseGet(() -> selectProviderTarget(ModelProvider.fromId(modelId)));
        if (!Boolean.TRUE.equals(target.getModelCandidate().getEnabled())) {
            throw new IllegalArgumentException("聊天模型未启用: " + modelId);
        }

        String providerId = target.getModelCandidate().getProvider();
        ChatClient client = chatClients.stream()
                .filter(candidate -> providerId.equals(candidate.provider()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("缺少聊天客户端: " + providerId));
        return client.chat(request, target);
    }

    private ModelTarget selectProviderTarget(ModelProvider provider) {
        return modelTargetProvider.selectChatCandidates(provider).stream()
                .filter(target -> Boolean.TRUE.equals(target.getModelCandidate().getEnabled()))
                .min(Comparator.comparing(target -> target.getModelCandidate().getPriority(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .orElseThrow(() -> new IllegalArgumentException("提供商没有启用的聊天模型: " + provider.getId()));
    }

    /**
     * 随机模型
     * @param request
     * @return
     */
    @Override
    public String doChat(ChatRequest request) {

        return "";
    }
}
