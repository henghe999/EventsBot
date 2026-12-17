package com.example.linear.common;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class ApiResponse<T> {

    private int code;
    private String message;
    private T data;
    private String traceId;

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(0, "success", data, TraceContext.getTraceId());
    }

    public static ApiResponse<Void> success() {
        return new ApiResponse<>(0, "success", null, TraceContext.getTraceId());
    }

    public static <T> ApiResponse<T> failure(int code, String message) {
        return new ApiResponse<>(code, message, null, TraceContext.getTraceId());
    }
}
