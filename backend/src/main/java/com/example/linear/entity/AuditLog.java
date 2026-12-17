package com.example.linear.entity;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class AuditLog {
    private Long id;
    private Long operatorId;
    private String operatorRole;
    private String action;
    private String targetType;
    private Long targetId;
    private String detail;
    private String ip;
    private LocalDateTime createdAt;
}
