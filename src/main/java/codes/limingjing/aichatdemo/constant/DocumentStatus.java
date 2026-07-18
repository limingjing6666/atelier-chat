package codes.limingjing.aichatdemo.constant;

/**
 * 知识库文档处理状态枚举。
 *
 * 存储说明:
 *   - MongoDB 中 status 字段仍以字符串形式存储(枚举名),与历史数据兼容。
 *   - 业务代码统一引用枚举常量,避免硬编码字符串拼写错误。
 */
public enum DocumentStatus {

    /** 正在解析分块 */
    PROCESSING,

    /** 处理完成,可被检索 */
    READY,

    /** 处理失败 */
    FAILED;
}
