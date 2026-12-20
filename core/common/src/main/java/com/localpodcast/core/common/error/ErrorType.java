package com.localpodcast.core.common.error;

/**
 * 统一的错误类型。
 *
 * <p>仓库层把底层异常（IO、超时、HTTP、解析、校验等）归一为该枚举，便于界面按类型决定提示与重试入口。
 */
public enum ErrorType {

    /** 网络不可用或连接失败。 */
    NETWORK,

    /** 请求超时。 */
    TIMEOUT,

    /** 服务端返回了错误状态码。 */
    HTTP,

    /** 读写等 IO 错误。 */
    IO,

    /** 内容解析失败（XML 损坏等）。 */
    PARSE,

    /** 参数校验失败（非法 URL 等）。 */
    VALIDATION,

    /** 资源不存在（404）。 */
    NOT_FOUND,

    /** 重复订阅。 */
    DUPLICATE,

    /** 本地存储错误。 */
    STORAGE,

    /** 操作被取消。 */
    CANCELLED,

    /** 其它未分类错误。 */
    UNKNOWN
}
