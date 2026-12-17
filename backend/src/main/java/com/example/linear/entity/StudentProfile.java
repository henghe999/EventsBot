package com.example.linear.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import lombok.Data;

@Data
public class StudentProfile {
    private Long id;
    private Long userId;
    private Long classId;
    private String nickname;
    private String realName;
    private String email;
    private BigDecimal rating;
    private Integer completedSessions;
    private BigDecimal avgRawScore;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
