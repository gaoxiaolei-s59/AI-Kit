package org.puregxl.ragent.model;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 模型提供
 */
@Getter
@RequiredArgsConstructor
public enum ModelProvider {

    OLLAMA("ollama"),

    BAI_LIAN("bailian"),

    SILICON_FLOW("siliconflow"),

    NOOP("noop");

    private final String id;

    public static ModelProvider fromId(String id) {
        for (ModelProvider provider : values()) {
            if (provider.id.equals(id)) {
                return provider;
            }
        }
        throw new IllegalArgumentException("未知的模型提供商 ID: " + id);
    }

}
