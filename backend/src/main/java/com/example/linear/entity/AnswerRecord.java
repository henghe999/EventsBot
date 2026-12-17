package com.example.linear.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class AnswerRecord {
    private Long id;
    private Long sessionId;
    private Long sessionItemId;
    private Long studentId;
    private String answerText;
    private String normalizedAnswer;
    private Integer isCorrect;
    private Integer usedSeconds;
    private BigDecimal timeScore;
    private BigDecimal rawScore;
    private LocalDateTime createdAt;
}
