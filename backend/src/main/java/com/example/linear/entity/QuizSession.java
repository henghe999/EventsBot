package com.example.linear.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class QuizSession {
    private Long id;
    private Long studentId;
    private String status;
    private Integer totalItems;
    private Integer answeredItems;
    private BigDecimal rawTotalScore;
    private BigDecimal internalScore;
    private BigDecimal ratingBefore;
    private BigDecimal ratingAfter;
    private BigDecimal ratingDelta;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
}
