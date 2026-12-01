package org.puregxl.ragent.chat;

import org.junit.jupiter.api.Test;
import org.puregxl.ragent.config.AIModelProperties;
import org.puregxl.ragent.model.ModelExecutor;
import org.puregxl.ragent.model.ModelHealthStore;
import org.puregxl.ragent.model.ModelProvider;
import org.puregxl.ragent.model.ModelTarget;
import org.puregxl.ragent.model.ModelTargetProvider;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LLMRouterServiceTest {

    private final AIModelProperties properties = new AIModelProperties();

    @Test
    void routesModelIdAndProviderId() {
        properties.getProviders().put("bailian", new AIModelProperties.ProviderConfig());
        properties.getChat().setCandidates(List.of(
                candidate("qwen-plus", 100, true),
                candidate("qwen-disabled", 1, false),
                candidate("qwen-flash", 10, true)
        ));

        LLMRouterService service = service(client(ModelProvider.BAI_LIAN, ModelTarget::getId));
        var request = new ChatRequest();
        assertThat(service.doChat("qwen-plus", request)).isEqualTo("qwen-plus");
        assertThat(service.doChat("bailian", request)).isEqualTo("qwen-flash");
        assertThatThrownBy(() -> service.doChat("qwen-disabled", request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("qwen-disabled");
    }

    @Test
    void fallsBackAcrossProvidersWhenTryingTheConfiguredDefault() {
        properties.getProviders().put("bailian", new AIModelProperties.ProviderConfig());
        properties.getProviders().put("ollama", new AIModelProperties.ProviderConfig());
        var local = candidate("local", 1, true);
        local.setProvider("ollama");
        properties.getChat().setDefaultModel("qwen-plus");
        properties.getChat().setCandidates(List.of(local, candidate("qwen-plus", 100, true)));
        List<String> attempts = new ArrayList<>();

        LLMRouterService service = service(
                client(ModelProvider.BAI_LIAN, target -> {
                    attempts.add(target.getId());
                    throw new IllegalStateException("unavailable");
                }),
                client(ModelProvider.OLLAMA, target -> {
                    attempts.add(target.getId());
                    return "local reply";
                }));

        assertThat(service.doChat(new ChatRequest())).isEqualTo("local reply");
        assertThat(attempts).containsExactly("qwen-plus", "local");

        attempts.clear();
        assertThatThrownBy(() -> service.doChat("qwen-plus", new ChatRequest()))
                .hasCauseInstanceOf(IllegalStateException.class);
        assertThat(attempts).containsExactly("qwen-plus");
    }

    private LLMRouterService service(ChatClient... clients) {
        return new LLMRouterService(new ModelTargetProvider(properties),
                new ModelExecutor(new ModelHealthStore(properties)), List.of(clients));
    }

    private ChatClient client(ModelProvider provider, Function<ModelTarget, String> call) {
        return new ChatClient() {
            @Override
            public String provider() {
                return provider.getId();
            }

            @Override
            public String chat(ChatRequest request, ModelTarget target) {
                return call.apply(target);
            }
        };
    }

    private AIModelProperties.ModelCandidate candidate(String id, int priority, boolean enabled) {
        var candidate = new AIModelProperties.ModelCandidate();
        candidate.setId(id);
        candidate.setProvider("bailian");
        candidate.setPriority(priority);
        candidate.setEnabled(enabled);
        return candidate;
    }
}
