package com.example.linear.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

public final class StudentDto {

    private StudentDto() {
    }

    @Data
    public static class UpdateSettingsRequest {
        @Size(max = 64, message = "nickname长度不能超过64")
        private String nickname;

        @Email(message = "email格式不正确")
        @Size(max = 128, message = "email长度不能超过128")
        private String email;
    }
}
