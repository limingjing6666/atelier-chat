package codes.limingjing.aichatdemo.functioncall;

import codes.limingjing.aichatdemo.pojo.ChatMemoryDocument;
import codes.limingjing.aichatdemo.pojo.ChatSession;
import codes.limingjing.aichatdemo.pojo.Memo;
import codes.limingjing.aichatdemo.pojo.UserProfile;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.agent.tool.ToolMemoryId;
import dev.langchain4j.data.message.ChatMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 记忆类工具:Hermes 范式的 user/memory 双目标管理 + 跨会话历史检索。
 */
@Component("memoryTools")
public class MemoryTools {

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private ToolSessionResolver sessionResolver;

    @Value("${rag.search.history-limit}")
    private int historyLimit;

    /**
     * 记忆管理工具(Hermes 范式)
     * 统一处理 add, replace, remove 操作,带有字符上限检测,强制 AI 自己做合并压缩。
     */
    @Tool("管理长期记忆，分为两类：" +
          "'user'（agent 对用户的认知）：用户是谁、是什么样的人。换一个 AI 助手这些信息依然有用。例：身份、性格、偏好、稳定的人际模式。" +
          "'memory'（agent 的工作笔记）：你在服务该用户时需要记住的事。换一个 AI 助手这些笔记就作废。例：环境配置、工具用法、你自己的角色设定、操作约束、教训记录。" +
          "何时调用：(1) 用户透露新的个人喜好、身份、项目背景；(2) 用户明确说'记住...'、'以后...'；(3) 用户纠正之前的认知；(4) 你发现自己反复犯某个错误需要记下教训。" +
          "何时不调用：(1) 闲聊临时信息（如'今天心情不好'）；(2) 单次对话上下文内的临时记忆（用 session_Search 检索历史）；(3) 7 天内会过时的事实。" +
          "参数 action：'add'（新增）、'replace'（替换，需 oldText）、'remove'（删除，需 oldText）。" +
          "参数 target：'user'（上限 1375 字符）或 'memory'（上限 2200 字符，多条累加）。" +
          "参数 content：精炼的记忆条目，必须写成声明式事实（'User prefers X' 而非 'Always do X'）。" +
          "参数 oldText：仅 replace/remove 时需要，必须是当前记忆中存在的唯一子串。" +
          "返回：成功返回操作成功提示；失败返回 '错误：...' 字符串（含当前内容供你参考）。" +
          "失败处理：若返回超字数错误，必须用 'replace' 操作合并/精简旧记忆，不要直接放弃。" +
          "多事实处理：若一次需要记录多条事实，按各自 target 分别调用本工具，不要合并成一条。")
    public String memory(@ToolMemoryId String sessionId,
                         @P("操作类型：'add'(新增), 'replace'(替换), 'remove'(删除)") String action,
                         @P("保存目标：'user'(agent 对用户的认知，换 AI 依然有用，上限 1375 字符) 或 'memory'(agent 的工作笔记，换 AI 就作废，上限 2200 字符)") String target,
                         @P("要保存或更新的具体内容，必须精炼") String content,
                         @P("仅在 replace 或 remove 时需要提供，必须是旧内容中的一段能唯一匹配的子串") String oldText) {

        String username = sessionResolver.resolveUserName(sessionId);
        if (username == null) return "会话已失效,无法操作记忆。";

        if ("user".equalsIgnoreCase(target)) {
            // 操作 UserProfile
            UserProfile profile = mongoTemplate.findById(username, UserProfile.class);
            if (profile == null) {
                profile = new UserProfile(username, "", new Date());
            }
            String summary = profile.getSummary() != null ? profile.getSummary() : "";

            if ("add".equalsIgnoreCase(action)) {
                String newSummary = summary + (summary.isEmpty() ? "" : "§") + content;
                if (newSummary.length() > 1375) {
                    return "错误：当前 user 档案超过 1375 字符限制 (当前 " + newSummary.length() + "/1375)。请使用 'replace' 操作精简、合并当前信息。当前内容: " + summary;
                }
                profile.setSummary(newSummary);
                profile.setUpdateTime(new Date());
                mongoTemplate.save(profile);
                return "用户画像 (user) 新增成功。";
            } else if ("replace".equalsIgnoreCase(action) || "remove".equalsIgnoreCase(action)) {
                if (oldText == null || oldText.isBlank() || !summary.contains(oldText)) {
                    return "错误：旧文本 (oldText) 未在记忆中找到。当前内容: " + summary;
                }
                String newSummary;
                if ("replace".equalsIgnoreCase(action)) {
                    newSummary = summary.replace(oldText, content);
                } else {
                    newSummary = summary.replace(oldText, "");
                }
                newSummary = newSummary.replace("§§", "§").replaceAll("^§|§$", "");

                if (newSummary.length() > 1375) {
                    return "错误：替换后仍然超过 1375 字符限制 (当前 " + newSummary.length() + "/1375)。请进一步压缩。当前内容: " + summary;
                }
                profile.setSummary(newSummary);
                profile.setUpdateTime(new Date());
                mongoTemplate.save(profile);
                return "用户画像 (user) " + action + " 成功。";
            } else {
                return "未知操作类型 action: " + action;
            }

        } else if ("memory".equalsIgnoreCase(target)) {
            // 操作 Memo
            if ("add".equalsIgnoreCase(action)) {
                List<Memo> memos = mongoTemplate.find(new Query(Criteria.where("userName").is(username)), Memo.class);
                int totalLen = memos.stream().mapToInt(m -> m.getFact().length()).sum() + content.length();
                if (totalLen > 2200) {
                    memos.sort(Comparator.comparing(Memo::getCreateTime));
                    Iterator<Memo> it = memos.iterator();
                    while (totalLen > 2200 && it.hasNext()) {
                        Memo oldest = it.next();
                        totalLen -= oldest.getFact().length();
                        mongoTemplate.remove(oldest);
                        it.remove();
                    }
                    if (totalLen > 2200) {
                        return "错误：单条记忆内容过长 (" + content.length() + " 字符)，请精简内容后重试。";
                    }
                }
                Memo memo = new Memo();
                memo.setUserName(username);
                memo.setFact(content);
                memo.setCreateTime(new Date());
                mongoTemplate.save(memo);
                return "工作笔记 (memory) 新增成功。";
            } else if ("replace".equalsIgnoreCase(action) || "remove".equalsIgnoreCase(action)) {
                if (oldText == null || oldText.isBlank()) {
                    return "错误：需要提供 oldText 参数以匹配要修改的记录。";
                }
                List<Memo> memos = mongoTemplate.find(new Query(Criteria.where("userName").is(username).and("fact").regex(oldText, "i")), Memo.class);
                if (memos.isEmpty()) {
                    return "错误：未找到匹配 oldText '" + oldText + "' 的工作笔记条目。";
                }
                if (memos.size() > 1) {
                    return "错误：匹配到多条记录，oldText 不够唯一，请提供更具体的子串。";
                }
                Memo targetMemo = memos.get(0);
                if ("remove".equalsIgnoreCase(action)) {
                    mongoTemplate.remove(targetMemo);
                    return "工作笔记 (memory) 删除成功。";
                } else {
                    targetMemo.setFact(targetMemo.getFact().replace(oldText, content));
                    targetMemo.setCreateTime(new Date());
                    mongoTemplate.save(targetMemo);
                    return "工作笔记 (memory) 替换成功。";
                }
            } else {
                return "未知操作类型 action: " + action;
            }
        }
        return "未知的 target，必须是 'user' 或 'memory'";
    }

    /**
     * 跨会话历史记录搜索工具
     * 替代低效且容易数据串线的自动向量库,改为 AI 主动调用的正则搜索。
     */
    @Tool("跨会话历史记录搜索：在当前用户的所有历史对话中按关键词检索。" +
          "何时调用：(1) 用户问'我们之前聊过XX吗'、'你记得我提过的...'；(2) 你需要回忆用户在其他会话透露过的信息以提供更贴合的回复。" +
          "何时不调用：(1) 当前会话内的上下文（直接看历史消息即可）；(2) 用户问的是知识库文档内容（用检索工具）；(3) 通用常识问题。" +
          "参数 keyword：精炼的关键词，避免过长的句子，以提高正则匹配命中率。" +
          "返回：匹配的历史对话片段（含消息类型标签）；无匹配返回 '没有找到...' 提示。" +
          "失败处理：若返回无匹配，告知用户'未在历史记录中找到相关内容'，不要编造历史。")
    public String session_Search(
            @ToolMemoryId String sessionId,
            @P("搜索关键词，需精炼以提高命中率") String keyword) {

        String username = sessionResolver.resolveUserName(sessionId);
        if (username == null) return "会话已失效,无法搜索历史。";

        // 1. 查出该用户的所有会话 ID
        List<ChatSession> sessions = mongoTemplate.find(new Query(Criteria.where("userName").is(username)), ChatSession.class);
        List<String> sessionIds = sessions.stream().map(ChatSession::getId).collect(Collectors.toList());

        if (sessionIds.isEmpty()) return "没有历史记录。";

        // 2. 在 ChatMemoryDocument 中搜索
        Query query = new Query();
        query.addCriteria(Criteria.where("_id").in(sessionIds).and("messagesJson").regex(keyword, "i"));
        query.limit(historyLimit);

        List<ChatMemoryDocument> memoryDocs = mongoTemplate.find(query, ChatMemoryDocument.class);

        if (memoryDocs.isEmpty()) {
            return "没有找到包含该关键词的历史对话记录。";
        }

        StringBuilder sb = new StringBuilder("找到了以下历史对话记录片段：\n");
        for (ChatMemoryDocument doc : memoryDocs) {
            for (ChatMessage msg : doc.toChatMessages()) {
                String text = msg.toString();
                if (text.toLowerCase().contains(keyword.toLowerCase())) {
                    sb.append("[").append(msg.type()).append("]: ").append(text).append("\n");
                }
            }
        }

        if (sb.toString().equals("找到了以下历史对话记录片段：\n")) {
            return "在检索到的会话中没有匹配到具体的文本内容。";
        }
        return sb.toString();
    }
}
