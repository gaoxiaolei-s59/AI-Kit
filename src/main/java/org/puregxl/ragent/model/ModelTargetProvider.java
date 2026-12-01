package org.puregxl.ragent.model;

import lombok.RequiredArgsConstructor;
import org.puregxl.ragent.config.AIModelProperties;
import org.springframework.stereotype.Component;


import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * 用来把配置类的配置封装起来提供给ChatClient
 */
@Component
@RequiredArgsConstructor
public class ModelTargetProvider {

    private final AIModelProperties aiModelProperties;

    /**
     * 获取指定提供商的聊天候选模型。
     */
    public List<ModelTarget> selectChatCandidates(ModelProvider modelProvider) {
        return aiModelProperties.getChat().getCandidates().stream()
                .filter(candidate -> modelProvider.getId().equals(candidate.getProvider()))
                .map(this::toModelTarget)
                .toList();
    }

    public List<ModelTarget> selectChatCandidates(boolean thinking) {
        AIModelProperties.ModelGroup chat = aiModelProperties.getChat();
        String preferredModel = thinking ? chat.getDeepThinkingModel() : chat.getDefaultModel();
        return chat.getCandidates().stream()
                .filter(candidate -> Boolean.TRUE.equals(candidate.getEnabled()))
                .filter(candidate -> !thinking || Boolean.TRUE.equals(candidate.getSupportsThinking()))
                .filter(candidate -> aiModelProperties.getProviders().get(candidate.getProvider()) != null)
                .sorted(Comparator.comparing((AIModelProperties.ModelCandidate candidate) ->
                                !Objects.equals(preferredModel, candidate.getId()))
                        .thenComparing(AIModelProperties.ModelCandidate::getPriority,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::toModelTarget)
                .toList();
    }

    public Optional<ModelTarget> findChatCandidate(String modelId) {
        return aiModelProperties.getChat().getCandidates().stream()
                .filter(candidate -> modelId.equals(candidate.getId()))
                .findFirst()
                .map(this::toModelTarget);
    }

    private ModelTarget toModelTarget(AIModelProperties.ModelCandidate candidate) {
        String providerId = candidate.getProvider();
        AIModelProperties.ProviderConfig providerConfig = aiModelProperties.getProviders().get(providerId);
        if (providerConfig == null) {
            throw new IllegalStateException("缺少模型提供商配置: " + providerId);
        }
        return new ModelTarget(candidate.getId(), candidate, providerConfig);
    }
}
