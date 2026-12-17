package com.example.linear.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

public final class AdminDto {

    private AdminDto() {
    }

    @Data
    public static class CreateTeacherRequest {
        @NotBlank(message = "username不能为空")
        @Size(min = 4, max = 64, message = "username长度需在4到64之间")
        private String username;

        @NotBlank(message = "password不能为空")
        @Size(min = 8, max = 32, message = "password长度需在8到32之间")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "password至少包含字母和数字")
        private String password;

        @NotBlank(message = "nickname不能为空")
        @Size(max = 64, message = "nickname长度不能超过64")
        private String nickname;
    }

    @Data
    public static class UpdateTeacherStatusRequest {
        @NotNull(message = "status不能为空")
        @Min(value = 0, message = "status只能为0或1")
        @Max(value = 1, message = "status只能为0或1")
        private Integer status;

        @Size(max = 255, message = "reason长度不能超过255")
        private String reason;
    }

    @Data
    public static class CreateClassRequest {
        @NotBlank(message = "className不能为空")
        @Size(max = 100, message = "className长度不能超过100")
        private String className;

        @NotNull(message = "teacherId不能为空")
        private Long teacherId;

        @NotBlank(message = "classCode不能为空")
        @Size(max = 32, message = "classCode长度不能超过32")
        private String classCode;
    }

    @Data
    public static class UpdateClassRequest {
        @NotBlank(message = "className不能为空")
        @Size(max = 100, message = "className长度不能超过100")
        private String className;

        @NotNull(message = "teacherId不能为空")
        private Long teacherId;

        @NotNull(message = "status不能为空")
        @Min(value = 0, message = "status只能为0或1")
        @Max(value = 1, message = "status只能为0或1")
        private Integer status;
    }

    @Data
    public static class UpdateConfigRequest {
        @NotBlank(message = "value不能为空")
        @Size(max = 500, message = "value长度不能超过500")
        private String value;
    }
}
