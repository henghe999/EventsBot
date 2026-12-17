package com.example.linear.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class Question {
    private Long id;
    private String questionType;
    private String chapterCode;
    private String stem;
    private Integer difficultyLevel;
    private BigDecimal difficultyTheta;
    private BigDecimal difficultyWeight;
    private Integer status;
    private Long createdBy;
    private Long importBatchId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
