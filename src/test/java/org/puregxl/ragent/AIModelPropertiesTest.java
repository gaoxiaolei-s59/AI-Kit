package org.puregxl.ragent;

import org.junit.jupiter.api.Test;
import org.puregxl.ragent.config.AIModelProperties;
import org.puregxl.ragent.model.ModelProvider;
import org.puregxl.ragent.model.ModelTarget;
import org.puregxl.ragent.model.ModelTargetProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

@SpringBootTest(properties = "rag.default.dimension=1024")
class AIModelPropertiesTest {

    @Autowired
    private AIModelProperties aiModelProperties;
    
    @Autowired
    private ModelTargetProvider modelTargetProvider;

    @Test
    void bindsModelConfigurationFromApplicationYaml() {
        var ollama = aiModelProperties.getProviders().get("ollama");
        assertThat(ollama).isNotNull();
        assertThat(ollama.getEndpoints()).containsEntry("chat", "/v1/chat/completions");

        assertThat(aiModelProperties.getChat().getCandidates())
                .extracting(AIModelProperties.ModelCandidate::getId, AIModelProperties.ModelCandidate::getProvider)
                .contains(tuple("qwen3-local", "ollama"));

        assertThat(aiModelProperties.getEmbedding().getCandidates())
                .extracting(AIModelProperties.ModelCandidate::getDimension)
                .isNotEmpty()
                .containsOnly(1024);
        
        
    }


    @Test
    void test() {
        assertThat(modelTargetProvider.selectChatCandidates(ModelProvider.BAI_LIAN))
                .extracting(ModelTarget::getId)
                .contains("qwen-plus");
    }
    

}
