package com.example.linear.mapper;

import com.example.linear.entity.SystemConfigEntry;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SystemConfigMapper {

    private final BaseMapperSupport support;

    public List<SystemConfigEntry> findAll() {
        String sql = "SELECT * FROM system_configs ORDER BY config_key ASC";
        return support.namedJdbc().query(sql, Map.of(), support.rowMapper(SystemConfigEntry.class));
    }

    public Optional<SystemConfigEntry> findByKey(String configKey) {
        String sql = "SELECT * FROM system_configs WHERE config_key = :configKey";
        return support.namedJdbc()
            .query(sql, Map.of("configKey", configKey), support.rowMapper(SystemConfigEntry.class))
            .stream()
            .findFirst();
    }

    public void insert(String configKey, String configValue, String description, Long updatedBy, LocalDateTime updatedAt) {
        String sql = """
            INSERT INTO system_configs(config_key, config_value, description, updated_by, updated_at)
            VALUES(:configKey, :configValue, :description, :updatedBy, :updatedAt)
            """;
        Map<String, Object> params = support.newParams();
        params.put("configKey", configKey);
        params.put("configValue", configValue);
        params.put("description", description);
        params.put("updatedBy", updatedBy);
        params.put("updatedAt", support.timestamp(updatedAt));
        support.namedJdbc().update(sql, params);
    }

    public void update(String configKey, String configValue, Long updatedBy, LocalDateTime updatedAt) {
        String sql = """
            UPDATE system_configs
            SET config_value = :configValue, updated_by = :updatedBy, updated_at = :updatedAt
            WHERE config_key = :configKey
            """;
        Map<String, Object> params = support.newParams();
        params.put("configValue", configValue);
        params.put("updatedBy", updatedBy);
        params.put("updatedAt", support.timestamp(updatedAt));
        params.put("configKey", configKey);
        support.namedJdbc().update(sql, params);
    }
}
