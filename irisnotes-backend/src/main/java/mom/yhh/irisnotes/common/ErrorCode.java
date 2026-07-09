package mom.yhh.irisnotes.common;

import lombok.Getter;

/**
 * 业务错误码。0 表示成功，其余为业务异常。
 */
@Getter
public enum ErrorCode {

    SUCCESS(0, "success"),

    // 通用
    PARAM_INVALID(1006, "参数校验失败"),
    UNAUTHORIZED(1401, "未登录或登录已失效"),
    SYSTEM_ERROR(1500, "系统异常"),

    // 用户模块 10xx
    EMAIL_FORMAT_INVALID(1001, "邮箱格式错误"),
    EMAIL_ALREADY_REGISTERED(1002, "邮箱已注册"),
    CODE_SEND_TOO_FREQUENT(1003, "验证码发送过于频繁"),
    USERNAME_ALREADY_EXISTS(1004, "用户名已存在"),
    CODE_INVALID_OR_EXPIRED(1005, "验证码错误或过期"),
    ACCOUNT_OR_PASSWORD_ERROR(1007, "账号或密码错误"),
    ACCOUNT_DISABLED(1008, "账号已被禁用"),
    USER_NOT_FOUND(1009, "用户不存在"),

    // 博客模块 20xx
    BLOG_NOT_FOUND(2001, "博客不存在"),
    BLOG_NO_PERMISSION(2003, "无操作权限"),
    BLOG_CONTENT_TOO_LARGE(2004, "正文内容过大"),
    BLOG_FILE_CREATE_FAILED(2005, "正文文件创建失败"),
    BLOG_FILE_IO_FAILED(2006, "正文文件写入/读取失败"),

    // 文件上传 30xx
    FILE_EMPTY(3001, "上传文件为空"),
    FILE_TOO_LARGE(3002, "文件大小超出限制"),
    FILE_TYPE_NOT_ALLOWED(3003, "不支持的文件类型"),
    FILE_UPLOAD_FAILED(3004, "文件上传失败");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
