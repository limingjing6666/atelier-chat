package codes.limingjing.aichatdemo.service;

/**
 * 系统提示词构建服务:组装 Agent Soul + 用户画像 + 工作笔记 + 文件上下文。
 */
public interface SystemPromptBuilder {

    /**
     * 构建完整的系统提示词。
     * 结构:固定前缀(Soul + 指令) + 动态上下文(文件 + 画像 + 工作笔记) + 固定后缀(UI指令 + 容量提示)
     *
     * @param soulContent  Agent Soul 性格设定
     * @param profileText  用户画像文本(target=user)
     * @param memoryText   工作笔记文本(target=memory)
     * @param fileContext  会话文件上下文
     * @return 完整的系统提示词
     */
    String build(String soulContent, String profileText, String memoryText, String fileContext);
}
