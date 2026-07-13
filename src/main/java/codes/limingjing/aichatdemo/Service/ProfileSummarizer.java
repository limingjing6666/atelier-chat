package codes.limingjing.aichatdemo.Service;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.service.V;
import dev.langchain4j.service.spring.AiService;

/**
 * 用户画像总结器（第三层记忆的核心 AI 服务）。
 *
 * 这个接口的作用：
 *   接收「旧画像」+「本轮对话内容」，让大模型增量合并出一份新的用户画像。
 *
 * 调用时机：
 *   每次流式对话完成后，在 Controller 的 onCompleteResponse 回调中，
 *   通过 CompletableFuture.runAsync 异步调用，不阻塞用户的聊天体验。
 *
 * 设计要点：
 *   - 用非流式的 chatModel（不是 streamingChatModel），因为画像总结不需要流式输出。
 *   - @SystemMessage 告诉大模型它的角色是"画像分析师"，要精炼、去重、合并。
 *   - @UserMessage 通过模板变量 {{oldProfile}} 和 {{conversation}} 传入动态内容。
 */
@AiService(chatModel = "openAiChatModel")
public interface ProfileSummarizer {

    /**
     * 根据旧画像和本轮对话内容，生成更新后的用户画像。
     *
     * @param oldProfile   旧画像文本（如果是新用户则传 "暂无"）
     * @param conversation 本轮对话内容（格式："用户问：xxx\nAI答：xxx"）
     * @return 更新后的用户画像文本（纯文本，不超过500字）
     */
    @SystemMessage("""
        你是一个用户画像分析师。你的任务是根据对话内容，提取出关于用户的关键个人信息。
        
        规则：
        1. 如果有旧画像，在旧画像的基础上合并更新，去除重复项，保留所有有价值的信息。
        2. 只提取关于「用户本人」的信息（比如姓名、年龄、职业、兴趣爱好、技术栈、饮食偏好、家乡等）。
        3. 不要提取 AI 回复中的知识内容，只关注用户透露的个人信息。
        4. 如果本轮对话中没有任何新的个人信息，直接原样返回旧画像即可。
        5. 输出一段精炼的用户画像描述，使用简洁的条目式格式，不超过500字。
        6. 只输出画像内容本身，不要有任何额外的解释、开头语或结尾语。
    """)
    @UserMessage("""
        旧画像：
        {{oldProfile}}
        
        本轮对话内容：
        {{conversation}}
        
        请输出更新后的用户画像：
    """)
    String summarize(@V("oldProfile") String oldProfile, @V("conversation") String conversation);
}
