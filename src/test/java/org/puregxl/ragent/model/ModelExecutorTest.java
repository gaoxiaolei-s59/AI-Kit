package org.puregxl.ragent.model;

import org.junit.jupiter.api.Test;
import org.puregxl.ragent.config.AIModelProperties;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModelExecutorTest {

    private final AIModelProperties properties = new AIModelProperties();
    private final ModelHealthStore healthStore = new ModelHealthStore(properties);
    private final ModelExecutor executor = new ModelExecutor(healthStore);

    @Test
    void reusesFallbackForAClientThatReturnsAnEmbedding() {
        properties.getSelection().setFailureThreshold(1);
        List<String> attempts = new ArrayList<>();
        Map<String, EmbeddingClient> clients = Map.of(
                "broken", text -> {
                    attempts.add(text);
                    throw new IOException("unavailable");
                },
                "ready", text -> List.of(0.5));
        List<ModelTarget> targets = List.of(target("missing"), target("broken"), target("ready"));

        for (int call = 0; call < 2; call++) {
            List<Double> result = executor.executeWithFallback(
                    targets, target -> clients.get(target.getId()),
                    (client, target) -> client.embed("sample"));
            assertThat(result).containsExactly(0.5);
        }
        assertThat(attempts).containsExactly("sample");
    }

    @Test
    void retainsTheLastFailureAsCause() {
        IOException failure = new IOException("unavailable");

        assertThatThrownBy(() -> executor.executeWithFallback(
                List.of(target("broken")), ModelTarget::getId,
                (client, target) -> { throw failure; }))
                .isInstanceOf(IllegalStateException.class)
                .hasCause(failure);
    }

    @Test
    void cancellationReleasesAHalfOpenProbeWithoutTryingAnotherModel() {
        properties.getSelection().setFailureThreshold(1);
        properties.getSelection().setOpenDurationMs(0L);
        healthStore.markFailure("probe");
        List<String> attempts = new ArrayList<>();
        CancellationException cancellation = new CancellationException("cancelled");

        assertThatThrownBy(() -> executor.executeWithFallback(
                List.of(target("probe"), target("backup")), ModelTarget::getId,
                (client, target) -> {
                    attempts.add(client);
                    throw cancellation;
                }))
                .isSameAs(cancellation);

        assertThat(attempts).containsExactly("probe");
        ModelHealthStore.CallPermit nextProbe = healthStore.allowCall("probe");
        assertThat(nextProbe).isNotNull();
        assertThat(nextProbe.halfOpenToken()).isPositive();
    }

    private ModelTarget target(String id) {
        ModelTarget target = new ModelTarget();
        target.setId(id);
        return target;
    }

    @FunctionalInterface
    private interface EmbeddingClient {
        List<Double> embed(String text) throws IOException;
    }
}
