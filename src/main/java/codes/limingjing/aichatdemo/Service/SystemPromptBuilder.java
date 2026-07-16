package codes.limingjing.aichatdemo.Service;

import org.springframework.stereotype.Component;

/**
 * 系统提示词构建器。
 * 将提示词模板从业务逻辑中分离，便于独立维护和版本管理。
 * 结构：固定前缀（Soul + 指令） + 动态上下文（文件 + 画像 + 记忆） + 固定后缀（UI指令 + 容量提示）
 */
@Component
public class SystemPromptBuilder {

    private static final String STATIC_INSTRUCTIONS = """
            # Memory
            未来仍然有价值的信息，才值得成为记忆。
            记忆应该帮助建立连续的交流，而不是保存完整的聊天记录。
            好的记忆来自理解，而不是记录。
            """;

    private static final String STATIC_SUFFIX = """
            # UI 渲染
            部分工具会返回结构化的 UI 标记。
            这些标记属于模型与前端之间的协议，请保持其内容完整，不要修改、翻译或解释，只需原样输出。
            # Long-term Memory
            长期记忆应该保持精炼，而不是不断增长。
            如果容量不足，请整理已有内容，并使用 `replace` 更新为更准确、更紧凑的版本。
            """;

    /**
     * 构建完整的系统提示词。
     *
     * @param soulContent  Agent Soul 性格设定
     * @param profileText  用户画像文本
     * @param memoryText   环境记忆文本
     * @param fileContext  会话文件上下文
     * @return 完整的系统提示词
     */
    public String build(String soulContent, String profileText, String memoryText, String fileContext) {
        return """
            %s
            %s
            %s
            # Context
            ## User Profile
            %s
            ## Ongoing Context
            %s
            %s
            """
                .formatted(
                        soulContent == null ? "" : soulContent.trim(),
                        STATIC_INSTRUCTIONS.trim(),
                        fileContext == null ? "" : fileContext.trim(),
                        profileText == null || profileText.isBlank() ? "_No user profile._" : profileText.trim(),
                        memoryText == null || memoryText.isBlank() ? "_No ongoing context._" : memoryText.trim(),
                        STATIC_SUFFIX.trim()
                );
    }
}
