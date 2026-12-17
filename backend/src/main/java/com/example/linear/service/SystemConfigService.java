package com.example.linear.service;

import com.example.linear.common.BusinessException;
import com.example.linear.common.ErrorCode;
import com.example.linear.entity.SystemConfigEntry;
import com.example.linear.mapper.SystemConfigMapper;
import com.example.linear.util.JsonUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class SystemConfigService {

    private static final String CONFIG_CACHE_KEY = "config:scoring";

    private final SystemConfigMapper systemConfigMapper;
    private final StringRedisTemplate stringRedisTemplate;

    public void seedDefaults() {
        LocalDateTime now = LocalDateTime.now();
        defaultConfigs().forEach((key, value) -> {
            if (systemConfigMapper.findByKey(key).isEmpty()) {
                systemConfigMapper.insert(key, value, key, 1L, now);
            }
        });
        systemConfigMapper.findByKey("rating.initial")
            .filter(item -> new BigDecimal(item.getConfigValue()).compareTo(BigDecimal.valueOf(1000)) == 0)
            .ifPresent(item -> systemConfigMapper.update("rating.initial", "0", 1L, now));
        clearCache();
    }

    public Map<String, String> getAllConfigValues() {
        String cached = stringRedisTemplate.opsForValue().get(CONFIG_CACHE_KEY);
        if (cached != null && !cached.isBlank()) {
            return JsonUtil.fromJson(cached, new TypeReference<LinkedHashMap<String, String>>() {
            });
        }
        Map<String, String> values = systemConfigMapper.findAll().stream()
            .collect(Collectors.toMap(
                SystemConfigEntry::getConfigKey,
                SystemConfigEntry::getConfigValue,
                (left, right) -> right,
                LinkedHashMap::new
            ));
        stringRedisTemplate.opsForValue().set(CONFIG_CACHE_KEY, JsonUtil.toJson(values), Duration.ofMinutes(30));
        return values;
    }

    public List<SystemConfigEntry> listConfigs() {
        return systemConfigMapper.findAll();
    }

    public int getInt(String key) {
        String value = getRequired(key);
        return Integer.parseInt(value);
    }

    public BigDecimal getDecimal(String key) {
        String value = getRequired(key);
        return new BigDecimal(value);
    }

    @Transactional
    public void updateConfig(String key, String value, Long updatedBy) {
        LocalDateTime now = LocalDateTime.now();
        if (systemConfigMapper.findByKey(key).isPresent()) {
            systemConfigMapper.update(key, value, updatedBy, now);
        } else {
            systemConfigMapper.insert(key, value, key, updatedBy, now);
        }
        clearCache();
    }

    public void clearCache() {
        stringRedisTemplate.delete(CONFIG_CACHE_KEY);
    }

    private String getRequired(String key) {
        String value = getAllConfigValues().get(key);
        if (value == null) {
            throw new BusinessException(ErrorCode.BIZ_RULE, "缺少系统配置: " + key);
        }
        return value;
    }

    private Map<String, String> defaultConfigs() {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("quiz.totalItems", "20");
        values.put("score.fullTimeSeconds", "60");
        values.put("score.zeroTimeSeconds", "240");
        values.put("rating.initial", "0");
        values.put("rating.min", "0");
        values.put("rating.max", "3000");
        values.put("rating.k.new", "40");
        values.put("rating.k.middle", "28");
        values.put("rating.k.stable", "18");
        values.put("rating.delta.max", "35");
        values.put("selection.p.min", "0.45");
        values.put("selection.p.max", "0.75");
        values.put("answer.defaultTolerance", "0.001");
        return values;
    }
}
