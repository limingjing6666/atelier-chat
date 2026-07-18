package codes.limingjing.aichatdemo.service.impl;

import codes.limingjing.aichatdemo.service.SystemPromptBuilder;
import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 系统提示词构建器。
 * 将提示词模板从业务逻辑中分离,模板文本外置到 resources/prompts/ 目录。
 * 结构:固定前缀(Soul + 指令) + 动态上下文(文件 + 画像 + 记忆) + 固定后缀(UI指令 + 容量提示)
 */
@Component
public class SystemPromptBuilderImpl implements SystemPromptBuilder {

    private String staticInstructions;
    private String staticSuffix;

    @PostConstruct
    public void loadPrompts() {
        staticInstructions = loadResource("prompts/system-instructions.md");
        staticSuffix = loadResource("prompts/system-suffix.md");
    }

    private String loadResource(String path) {
        try (InputStream in = new ClassPathResource(path).getInputStream()) {
            return StreamUtils.copyToString(in, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("加载提示词文件失败: " + path, e);
        }
    }

    /**
     * 构建完整的系统提示词。
     *
     * @param soulContent  Agent Soul 性格设定
     * @param profileText  用户画像文本(target=user)
     * @param memoryText   工作笔记文本(target=memory)
     * @param fileContext  会话文件上下文
     * @return 完整的系统提示词
     */
    @Override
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
                        staticInstructions.trim(),
                        fileContext == null ? "" : fileContext.trim(),
                        profileText == null || profileText.isBlank() ? "_No user profile._" : profileText.trim(),
                        memoryText == null || memoryText.isBlank() ? "_No ongoing context._" : memoryText.trim(),
                        staticSuffix.trim()
                );
    }
}
