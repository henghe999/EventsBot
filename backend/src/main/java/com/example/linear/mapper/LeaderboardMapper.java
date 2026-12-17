package com.example.linear.mapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LeaderboardMapper {

    private final BaseMapperSupport support;

    public List<Map<String, Object>> pageGlobal(long offset, long limit) {
        String sql = """
            SELECT sp.user_id AS studentId, sp.class_id AS classId, sp.nickname, sp.rating,
                   sp.completed_sessions AS completedSessions, sp.avg_raw_score AS avgRawScore,
                   c.class_name AS className, u.username
            FROM student_profiles sp
            JOIN users u ON u.id = sp.user_id
            JOIN classes c ON c.id = sp.class_id
            WHERE u.status = 1
            ORDER BY sp.rating DESC, sp.completed_sessions DESC, sp.user_id ASC
            LIMIT :offset, :limit
            """;
        return support.namedJdbc().queryForList(sql, Map.of("offset", offset, "limit", limit));
    }

    public long countGlobal() {
        Long result = support.namedJdbc().queryForObject("""
            SELECT COUNT(*)
            FROM student_profiles sp
            JOIN users u ON u.id = sp.user_id
            WHERE u.status = 1
            """, Map.of(), Long.class);
        return result == null ? 0 : result;
    }

    public List<Map<String, Object>> pageByClass(Long classId, long offset, long limit) {
        String sql = """
            SELECT sp.user_id AS studentId, sp.class_id AS classId, sp.nickname, sp.rating,
                   sp.completed_sessions AS completedSessions, sp.avg_raw_score AS avgRawScore,
                   c.class_name AS className, u.username
            FROM student_profiles sp
            JOIN users u ON u.id = sp.user_id
            JOIN classes c ON c.id = sp.class_id
            WHERE u.status = 1 AND sp.class_id = :classId
            ORDER BY sp.rating DESC, sp.completed_sessions DESC, sp.user_id ASC
            LIMIT :offset, :limit
            """;
        return support.namedJdbc().queryForList(sql, Map.of("classId", classId, "offset", offset, "limit", limit));
    }

    public long countByClass(Long classId) {
        Long result = support.namedJdbc().queryForObject("""
            SELECT COUNT(*)
            FROM student_profiles sp
            JOIN users u ON u.id = sp.user_id
            WHERE u.status = 1 AND sp.class_id = :classId
            """, Map.of("classId", classId), Long.class);
        return result == null ? 0 : result;
    }

    public long calculateGlobalRank(Long studentId, BigDecimal rating, Integer completedSessions) {
        String sql = """
            SELECT COUNT(*) + 1
            FROM student_profiles sp
            JOIN users u ON u.id = sp.user_id
            WHERE u.status = 1
              AND (
                    sp.rating > :rating
                 OR (sp.rating = :rating AND sp.completed_sessions > :completedSessions)
                 OR (sp.rating = :rating AND sp.completed_sessions = :completedSessions AND sp.user_id < :studentId)
              )
            """;
        Long result = support.namedJdbc().queryForObject(sql, Map.of(
            "rating", rating,
            "completedSessions", completedSessions,
            "studentId", studentId
        ), Long.class);
        return result == null ? 1 : result;
    }

    public long calculateClassRank(Long classId, Long studentId, BigDecimal rating, Integer completedSessions) {
        String sql = """
            SELECT COUNT(*) + 1
            FROM student_profiles sp
            JOIN users u ON u.id = sp.user_id
            WHERE u.status = 1
              AND sp.class_id = :classId
              AND (
                    sp.rating > :rating
                 OR (sp.rating = :rating AND sp.completed_sessions > :completedSessions)
                 OR (sp.rating = :rating AND sp.completed_sessions = :completedSessions AND sp.user_id < :studentId)
              )
            """;
        Long result = support.namedJdbc().queryForObject(sql, Map.of(
            "classId", classId,
            "rating", rating,
            "completedSessions", completedSessions,
            "studentId", studentId
        ), Long.class);
        return result == null ? 1 : result;
    }
}
