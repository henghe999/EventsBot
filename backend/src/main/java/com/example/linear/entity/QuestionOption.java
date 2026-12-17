package com.example.linear.entity;

import lombok.Data;

@Data
public class QuestionOption {
    private Long id;
    private Long questionId;
    private String optionKey;
    private String optionText;
    private Integer sortOrder;
}
