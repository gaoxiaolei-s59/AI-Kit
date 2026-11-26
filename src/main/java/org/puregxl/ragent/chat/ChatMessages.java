package org.puregxl.ragent.chat;


import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ChatMessages {

    public enum Role {
        System,

        User,

        ASSISTANT;

        public static Role fromString(String value) {
            for (Role role: Role.values()) {
                if (role.name().equals(value)) {
                    return role;
                }
            }
            throw new IllegalArgumentException("无效的角色类型: " + value);
        }
    }



    public ChatMessages(Role role, String content) {
        this.content = content;
        this.role = role;
    }


    /**
     * 当前消息的角色（系统 / 用户 / 助手）
     */
    private Role role;

    /**
     * 消息的具体文本内容
     */
    private String content;

    /**
     * 深度思考内容（仅 ASSISTANT 角色可能携带）
     */
    private String thinkingContent;

    /**
     * 深度思考耗时（秒，仅 ASSISTANT 角色可能携带）
     */
    private Integer thinkingDuration;


    public static ChatMessages user(String content) {
        return new ChatMessages(Role.User, content);
    }


    public static ChatMessages system(String content) {
        return new ChatMessages(Role.System, content);
    }


    public static ChatMessages assistant(String content) {
        return new ChatMessages(Role.ASSISTANT, content);
    }

}
