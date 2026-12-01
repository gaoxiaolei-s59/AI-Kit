package org.puregxl.ragent.model;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.function.Function;

/**
 * 按候选顺序调用模型，统一处理健康检查和回退。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ModelExecutor {

    private final ModelHealthStore healthStore;

    public <C, T> T executeWithFallback(List<ModelTarget> targets,
                                        Function<ModelTarget, C> clientResolver,
                                        ModelCaller<C, T> caller) {
        if (targets == null || targets.isEmpty()) {
            throw new IllegalStateException("没有配置可用的模型候选");
        }

        Exception lastFailure = null;
        for (ModelTarget target : targets) {
            if (Thread.currentThread().isInterrupted()) {
                throw new CancellationException("模型调用已中断");
            }

            String modelId = target.getId();
            C client = clientResolver.apply(target);
            if (client == null) {
                log.debug("跳过未注册客户端的模型 {}", modelId);
                continue;
            }
            ModelHealthStore.CallPermit permit = healthStore.allowCall(modelId);
            if (permit == null) {
                continue;
            }

            try {
                T response;
                try {
                    response = caller.call(client, target);
                } catch (CancellationException exception) {
                    throw exception;
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    CancellationException cancellation = new CancellationException("模型调用已中断");
                    cancellation.initCause(exception);
                    throw cancellation;
                } catch (Exception failure) {
                    lastFailure = failure;
                    healthStore.markFailure(modelId);
                    log.warn("模型 {} 调用失败，尝试后续候选 ({})", modelId, failure.getClass().getSimpleName());
                    continue;
                }
                healthStore.markSuccess(modelId);
                return response;
            } finally {
                healthStore.releaseHalfOpenPermit(permit);
            }
        }

        if (lastFailure != null) {
            throw new IllegalStateException("所有可调用的模型均调用失败", lastFailure);
        }
        throw new IllegalStateException("没有可调用的模型候选，请检查客户端注册和熔断状态");
    }
}
