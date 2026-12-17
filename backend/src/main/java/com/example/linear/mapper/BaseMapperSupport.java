package com.example.linear.mapper;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.BeanPropertyRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BaseMapperSupport {

    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public NamedParameterJdbcTemplate namedJdbc() {
        return namedParameterJdbcTemplate;
    }

    public <T> BeanPropertyRowMapper<T> rowMapper(Class<T> type) {
        return BeanPropertyRowMapper.newInstance(type);
    }

    public Long insertAndReturnId(String sql, Map<String, ?> source) {
        GeneratedKeyHolder keyHolder = new GeneratedKeyHolder();
        namedParameterJdbcTemplate.update(sql, new MapSqlParameterSource(source), keyHolder);
        Number key = keyHolder.getKey();
        return key == null ? null : key.longValue();
    }

    public Map<String, Object> newParams() {
        return new HashMap<>();
    }

    public LocalDateTime now() {
        return LocalDateTime.now();
    }

    public Timestamp timestamp(LocalDateTime time) {
        return time == null ? null : Timestamp.valueOf(time);
    }
}
