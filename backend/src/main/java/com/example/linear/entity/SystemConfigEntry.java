package com.example.linear.entity;

import java.time.LocalDateTime;
import lombok.Data;

@Data
public class SystemConfigEntry {
    private Long id;
    private String configKey;
    private String configValue;
    private String description;
    private Long updatedBy;
    private LocalDateTime updatedAt;
}
