package com.example.linear.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

public final class QuizDto {

    private QuizDto() {
    }

    @Data
    public static class SubmitAnswerRequest {
        @NotNull(message = "itemNo不能为空")
        private Integer itemNo;

        @NotBlank(message = "answer不能为空")
        private String answer;

        private String clientSubmitAt;

        private Boolean deferNextQuestion;
    }
}
