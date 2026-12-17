package com.example.linear.common;

public enum ErrorCode {
    SUCCESS(0, "success"),
    BAD_REQUEST(40001, "参数错误"),
    UNAUTHORIZED(40101, "未登录或 token 无效"),
    FORBIDDEN(40301, "无权限访问"),
    NOT_FOUND(40401, "资源不存在"),
    CONFLICT(40901, "重复操作"),
    BIZ_RULE(42201, "业务规则不满足"),
    INTERNAL_ERROR(50001, "系统异常");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
