package codes.limingjing.aichatdemo.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

/**
 * 用户画像（agent 对用户的认知）。
 *
 * 每个用户只有一份画像，存在 MongoDB 的 user_profiles 集合中。
 * 画像内容是 agent 通过 memory 工具主动记录的用户事实，
 * 用 § 分隔多条，例如："用户是一名Java后端开发者§不吃香菜§对花生过敏"。
 *
 * 使用场景：
 *   1. agent 在对话中调用 memory 工具(target=user)主动写入/更新。
 *   2. 反思 Agent(MemoryReflectionService)每 N 轮异步检查是否需要补充。
 *   3. 每次新对话开始时，注入到系统提示词的 User Profile 段，让 AI 从第一句话就"认识你"。
 *
 * 为什么 summary 是一段自由文本，而不是拆成 name/age/hobby 等固定字段？
 *   因为用户画像的维度是不可预知的（职业、饮食禁忌、宠物名字、代码习惯……），
 *   让大模型自己用自然语言总结是最灵活的方案。
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
@Document(collection = "user_profiles")
public class UserProfile {

    /**
     * 用户名，直接当主键。一个用户只有一份画像。
     * 与 ChatSession.userName 和登录系统的 username 完全一致。
     */
    @Id
    private String userName;

    /**
     * 大模型总结出来的用户画像文本。
     * 每次对话结束后会被增量更新（旧画像 + 新对话 → 合并总结）。
     */
    private String summary;

    /**
     * 画像最近一次更新时间。
     */
    private Date updateTime;
}
