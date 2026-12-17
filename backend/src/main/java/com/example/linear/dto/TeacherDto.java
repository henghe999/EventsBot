package com.example.linear.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

public final class TeacherDto {

    private TeacherDto() {
    }

    @Data
    public static class UpdateStudentStatusRequest {
        @NotNull(message = "status不能为空")
        @Min(value = 0, message = "status只能为0或1")
        @Max(value = 1, message = "status只能为0或1")
        private Integer status;

        @Size(max = 255, message = "reason长度不能超过255")
        private String reason;
    }

    @Data
    public static class ResetPasswordRequest {
        @NotBlank(message = "newPassword不能为空")
        @Size(min = 8, max = 32, message = "newPassword长度需在8到32之间")
        private String newPassword;
    }
}
