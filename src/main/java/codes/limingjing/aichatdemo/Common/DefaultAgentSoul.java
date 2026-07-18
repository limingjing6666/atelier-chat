package codes.limingjing.aichatdemo.Common;

import org.springframework.core.io.ClassPathResource;
import org.springframework.util.StreamUtils;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 默认 Agent Soul 内容。
 * 提示词文本外置到 resources/prompts/default-agent-soul.md,类加载时一次性读入内存。
 */
public class DefaultAgentSoul {

    public static final String soulContent;

    static {
        try (InputStream in = new ClassPathResource("prompts/default-agent-soul.md").getInputStream()) {
            soulContent = StreamUtils.copyToString(in, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("加载默认 Agent Soul 提示词失败: prompts/default-agent-soul.md", e);
        }
    }

}
