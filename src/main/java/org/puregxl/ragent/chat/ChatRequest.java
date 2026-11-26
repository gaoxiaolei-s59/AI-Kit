// Adapted from RAgent with AI-Kit's message types and request parameters.
package org.puregxl.ragent.chat;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 大模型调用所需要的请求内容
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ChatRequest {

    /**
     * 多轮对话内容
     */
    private List<ChatMessages> messages;


    /**
     * 采样温度参数，取值通常为 0～2
     * <p>
     * 数值越小，输出越稳定、保守；数值越大，生成内容越发散、创造性更强
     * 例如：问答场景可用 0.1～0.5，创作类可用 0.7 以上
     * </p>
     */
    private Double temperature;

    /**
     * nucleus sampling（Top-P）参数
     * <p>
     * 表示从累积概率为 P 的词集合中采样，常与 {@link #temperature} 搭配使用
     * 一般取值在 0.8～0.95 之间，越小越保守
     * 若为 {@code null} 则使用模型默认值
     * </p>
     */
    private Double topP;

    /**
     * Top-K 采样参数
     * <p>
     * 表示每一步只从概率最高的 K 个 token 中采样，常与 {@link #temperature}
     * 或 {@link #topP} 搭配使用。K 越小越保守，K 越大越发散
     * 若为 {@code null} 则使用模型默认值
     * </p>
     */
    private Integer topK;

    /**
     * 限制模型本次回答最多生成的 token 数量
     * <p>
     * 可用于控制回复长度与成本；若为 {@code null}，则走模型或服务端默认配置
     * </p>
     */
    private Integer maxTokens;

    /**
     * 可选：是否启用「思考模式」开关
     * <p>
     * 占坑字段，用于兼容支持思考过程 / reasoning 扩展能力的模型，
     * 具体含义由对接的大模型服务决定（例如是否返回中间推理过程等）
     * 不支持该能力的实现可以忽略该字段
     * </p>
     */
    private Boolean thinking;

    /**
     * 可选：是否启用工具调用（Tool Calling / Function Calling）
     * <p>
     * 当前预留字段，方便后续扩展为带工具调用能力的对话请求：
     * <ul>
     *   <li>{@code false}：只进行纯文本对话</li>
     *   <li>{@code true}：允许模型按照定义调用工具 / 函数</li>
     * </ul>
     * 具体工具列表、调用结果处理由上层或实现层定义
     * </p>
     */
    private Boolean enableTools;


}
