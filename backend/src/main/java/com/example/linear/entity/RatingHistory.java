package com.example.linear.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class RatingHistory {
    private Long id;
    private Long studentId;
    private Long sessionId;
    private BigDecimal ratingBefore;
    private BigDecimal ratingAfter;
    private BigDecimal ratingDelta;
    private String reason;
    private LocalDateTime createdAt;
}
