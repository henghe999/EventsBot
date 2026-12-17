package com.example.linear.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

public final class AuthDto {

    private AuthDto() {
    }

    @Data
    public static class RegisterRequest {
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

        @NotBlank(message = "classCode不能为空")
        private String classCode;
    }

    @Data
    public static class LoginRequest {
        @NotBlank(message = "username不能为空")
        private String username;

        @NotBlank(message = "password不能为空")
        private String password;
    }

    @Data
    public static class ChangePasswordRequest {
        @NotBlank(message = "oldPassword不能为空")
        private String oldPassword;

        @NotBlank(message = "newPassword不能为空")
        @Size(min = 8, max = 32, message = "newPassword长度需在8到32之间")
        @Pattern(regexp = "^(?=.*[A-Za-z])(?=.*\\d).+$", message = "newPassword至少包含字母和数字")
        private String newPassword;
    }
}
