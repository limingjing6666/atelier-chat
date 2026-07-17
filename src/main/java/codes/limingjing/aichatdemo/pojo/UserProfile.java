package codes.limingjing.aichatdemo.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

/**
 * 用户画像（第三层记忆：核心档案记忆 Core Memory）。
 *
 * 每个用户只有一份画像，存在 MongoDB 的 user_profiles 集合中。
 * 画像内容是大模型根据历史对话自动总结出来的自然语言文本，
 * 例如："用户是一名Java后端开发者，老家河南信阳，不吃香菜，对花生过敏"。
 *
 * 使用场景：
 *   1. 每次对话结束后，后台异步调用大模型，把本轮对话中提到的用户信息
 *      与旧画像合并，生成新画像并写回数据库。
 *   2. 每次新对话开始时，通过 SystemMessageProvider 把画像注入到系统提示词里，
 *      让 AI 从第一句话就"认识你"。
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
