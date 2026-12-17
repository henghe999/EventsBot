package com.example.linear.entity;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class QuestionImportBatch {
    private Long id;
    private String fileName;
    private Long createdBy;
    private Integer successCount;
    private Integer failedCount;
    private String failedDetail;
    private LocalDateTime createdAt;
}
