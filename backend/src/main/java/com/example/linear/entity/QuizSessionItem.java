package com.example.linear.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class QuizSessionItem {
    private Long id;
    private Long sessionId;
    private Integer itemNo;
    private Long questionId;
    private String questionSnapshot;
    private BigDecimal expectedProbability;
    private BigDecimal difficultyWeight;
    private LocalDateTime servedAt;
}
