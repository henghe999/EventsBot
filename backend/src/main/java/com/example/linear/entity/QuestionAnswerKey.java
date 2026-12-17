package com.example.linear.entity;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class QuestionAnswerKey {
    private Long id;
    private Long questionId;
    private String answerValue;
    private String answerType;
    private BigDecimal tolerance;
    private Integer isPrimary;
}
