package org.puregxl.ragent.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.puregxl.ragent.config.AIModelProperties;

/**
 * 封装模型需要的内容
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ModelTarget {
    private String id;

    private AIModelProperties.ModelCandidate modelCandidate;

    private AIModelProperties.ProviderConfig providerConfig;
}
