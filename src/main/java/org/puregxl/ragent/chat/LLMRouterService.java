package org.puregxl.ragent.chat;

import org.puregxl.ragent.model.ModelExecutor;
import org.puregxl.ragent.model.ModelProvider;
import org.puregxl.ragent.model.ModelTarget;
import org.puregxl.ragent.model.ModelTargetProvider;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class LLMRouterService implements LLMService {

    private final ModelTargetProvider modelTargetProvider;

    private final ModelExecutor modelExecutor;

    private final Map<String, ChatClient> chatClientMap;

    public LLMRouterService(ModelTargetProvider modelTargetProvider,
                            ModelExecutor modelExecutor,
                            List<ChatClient> chatClients) {
        this.modelTargetProvider = modelTargetProvider;
        this.modelExecutor = modelExecutor;
        this.chatClientMap = chatClients.stream()
                .collect(Collectors.toMap(ChatClient::provider, Function.identity()));
    }


    /**
     * 根据聊天候选模型 ID 或提供商 ID 路由请求。
     */
    @Override
    public String doChat(String modelId, ChatRequest request) {
        if (modelId == null || modelId.isBlank()) {
            throw new IllegalArgumentException("模型 ID 不能为空");
        }

        List<ModelTarget> targets = modelTargetProvider.findChatCandidate(modelId)
                .map(target -> {
                    if (!Boolean.TRUE.equals(target.getModelCandidate().getEnabled())) {
                        throw new IllegalArgumentException("聊天模型未启用: " + modelId);
                    }
                    return List.of(target);
                })
                .orElseGet(() -> selectProviderTargets(ModelProvider.fromId(modelId)));
        return executeChat(request, targets);
    }

    @Override
    public String doChat(ChatRequest request) {
        List<ModelTarget> targets = modelTargetProvider.selectChatCandidates(Boolean.TRUE.equals(request.getThinking()));
        return executeChat(request, targets);
    }

    private List<ModelTarget> selectProviderTargets(ModelProvider provider) {
        List<ModelTarget> targets = modelTargetProvider.selectChatCandidates(provider).stream()
                .filter(target -> Boolean.TRUE.equals(target.getModelCandidate().getEnabled()))
                .sorted(Comparator.comparing(target -> target.getModelCandidate().getPriority(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        if (targets.isEmpty()) {
            throw new IllegalArgumentException("提供商没有启用的聊天模型: " + provider.getId());
        }
        return targets;
    }

    private String executeChat(ChatRequest request, List<ModelTarget> targets) {
        return modelExecutor.executeWithFallback(
                targets,
                target -> chatClientMap.get(target.getModelCandidate().getProvider()),
                (client, target) -> client.chat(request, target));
    }
}
