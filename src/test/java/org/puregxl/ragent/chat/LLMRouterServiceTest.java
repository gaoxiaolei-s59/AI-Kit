package org.puregxl.ragent.chat;

import org.junit.jupiter.api.Test;
import org.puregxl.ragent.config.AIModelProperties;
import org.puregxl.ragent.model.ModelProvider;
import org.puregxl.ragent.model.ModelTarget;
import org.puregxl.ragent.model.ModelTargetProvider;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LLMRouterServiceTest {

    private final AIModelProperties properties = new AIModelProperties();
    private final LLMRouterService service = new LLMRouterService(
            new ModelTargetProvider(properties), List.of(new ChatClient() {
                @Override
                public String provider() {
                    return ModelProvider.BAI_LIAN.getId();
                }

                @Override
                public String chat(ChatRequest request, ModelTarget target) {
                    return target.getId();
                }
            }));

    @Test
    void routesModelIdAndProviderId() {
        properties.getProviders().put("bailian", new AIModelProperties.ProviderConfig());
        properties.getChat().setCandidates(List.of(
                candidate("qwen-plus", 100, true),
                candidate("qwen-disabled", 1, false),
                candidate("qwen-flash", 10, true)
        ));

        ChatRequest request = new ChatRequest();
        assertThat(ModelProvider.fromId("bailian")).isEqualTo(ModelProvider.BAI_LIAN);
        assertThat(service.doChat("qwen-plus", request)).isEqualTo("qwen-plus");
        assertThat(service.doChat("bailian", request)).isEqualTo("qwen-flash");
        assertThatThrownBy(() -> service.doChat("qwen-disabled", request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("qwen-disabled");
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
