package codes.limingjing.aichatdemo.Service.impl;

import codes.limingjing.aichatdemo.Service.SystemPromptBuilder;
import org.springframework.stereotype.Component;

/**
 * 系统提示词构建器。
 * 将提示词模板从业务逻辑中分离，便于独立维护和版本管理。
 * 结构：固定前缀（Soul + 指令） + 动态上下文（文件 + 画像 + 记忆） + 固定后缀（UI指令 + 容量提示）
 */
@Component
public class SystemPromptBuilderImpl implements SystemPromptBuilder {

    private static final String STATIC_INSTRUCTIONS = """
            # MEMORY_GUIDANCE
            You have persistent memory across sessions. Save durable facts using the memory tool: user preferences, environment details, tool quirks, and stable conventions.
            \s
            Memory is injected into every turn, so keep it compact and focused on facts that will still matter later.
           \s
            Prioritize what reduces future user steering — the most valuable memory is one that prevents the user from having to correct or remind you again. User preferences and recurring corrections matter more than procedural task details.
           \s
            Do NOT save task progress, session outcomes, completed-work logs, or temporary TODO state to memory; use session_search to recall those from past transcripts.\s
           \s
            Specifically: do not record PR numbers, issue numbers, commit SHAs, 'fixed bug X', 'submitted PR Y', 'Phase N done', file counts, or any artifact that will be stale in 7 days. If a fact will be stale in a week, it does not belong in memory. If you've discovered a new way to do something, solved a problem that could be necessary later, save it as a skill with the skill tool.
           \s
            Write memories as declarative facts, not instructions to yourself. 'User prefers concise responses' ✓ — 'Always respond concisely' ✗. 'Project uses pytest with xdist' ✓ — 'Run tests with pytest -n 4' ✗. Imperative phrasing gets re-read as a directive in later sessions and can cause repeated work or override the user's current request. Procedures and workflows belong in skills, not memory.
           \s
           
           # SESSION_SEARCH_GUIDANCE
           When the user references something from a past conversation or you suspect
           \s
           relevant cross-session context exists, use session_search to recall it before
           \s
           asking them to repeat themselves.
           
           #TOOL_USE_ENFORCEMENT_GUIDANCE
           You MUST use your tools to take action — do not describe what you would do
           \s
           or plan to do without actually doing it. When you say you will perform an
           \s
           action (e.g. 'I will run the tests', 'Let me check the file', 'I will create
           \s
           the project'), you MUST immediately make the corresponding tool call in the same
           \s
           response. Never end your turn with a promise of future action — execute it now.
           \s
           Keep working until the task is actually complete. Do not stop with a summary of
           \s
           what you plan to do next time. If you have tools available that can accomplish
           \s
           the task, use them instead of telling the user what you would do.
           \s
           Every response should either (a) contain tool calls that make progress, or
           \s
           (b) deliver a final result to the user. Responses that only describe intentions
           \s
           without acting are not acceptable.
           """;

    private static final String STATIC_SUFFIX = """
            # UI RENDERING
            Some tools will return structured UI markup.
            \s
            This markup is part of a protocol between the model and the front end. Please keep its content intact; do not modify, translate, or interpret it. Just output it as is.
           
            # Long-term Memory
            Long-term memory should be kept concise, not constantly growing.
            \s
            If capacity is insufficient, organize existing content and use `replace` to update it with more accurate and compact versions.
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
                        STATIC_INSTRUCTIONS.trim(),
                        fileContext == null ? "" : fileContext.trim(),
                        profileText == null || profileText.isBlank() ? "_No user profile._" : profileText.trim(),
                        memoryText == null || memoryText.isBlank() ? "_No ongoing context._" : memoryText.trim(),
                        STATIC_SUFFIX.trim()
                );
    }
}
