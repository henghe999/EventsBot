package com.example.linear.entity;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class ClassRoom {
    private Long id;
    private String className;
    private String classCode;
    private Long teacherId;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
