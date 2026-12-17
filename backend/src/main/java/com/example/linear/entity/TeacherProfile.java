package com.example.linear.entity;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class TeacherProfile {
    private Long id;
    private Long userId;
    private String nickname;
    private String realName;
    private String email;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
