package codes.limingjing.aichatdemo.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Date;

/**
 * Agent Soul (灵魂预设)。
 *
 * 这是一个独立于会话的配置实体，代表了 AI 的性格、语气或专业背景。
 * 例如：暴躁老哥、温柔学妹、资深架构师等。
 *
 * 每个用户可以创建并管理自己名下的多个 Soul。
 * 创建 ChatSession 时可选择绑定一个 Soul，绑定后不可修改。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "agent_souls")
public class AgentSoul {

    /** 唯一 ID，MongoDB 自动生成 */
    @Id
    private String id;

    /** 所属用户名（仅该用户可见和使用） */
    private String userName;

    /** Soul 的名称，例如 "资深架构师" */
    private String name;

    /** 
     * Soul 的具体提示词内容。
     * 例如："你是一个资深的Java架构师，说话风格简练、一针见血..." 
     */
    private String content;

    /** 创建时间 */
    private Date createTime;

    /** 最近一次更新时间 */
    private Date updateTime;
}
