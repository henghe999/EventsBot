package com.example.linear.mapper;

import com.example.linear.entity.StudentProfile;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StudentMapper {

    private final BaseMapperSupport support;

    public Optional<StudentProfile> findByUserId(Long userId) {
        String sql = "SELECT * FROM student_profiles WHERE user_id = :userId";
        return support.namedJdbc()
            .query(sql, Map.of("userId", userId), support.rowMapper(StudentProfile.class))
            .stream()
            .findFirst();
    }

    public Long insert(StudentProfile profile) {
        String sql = """
            INSERT INTO student_profiles(user_id, class_id, nickname, real_name, email, rating, completed_sessions, avg_raw_score, created_at, updated_at)
            VALUES(:userId, :classId, :nickname, :realName, :email, :rating, :completedSessions, :avgRawScore, :createdAt, :updatedAt)
            """;
        Map<String, Object> params = support.newParams();
        params.put("userId", profile.getUserId());
        params.put("classId", profile.getClassId());
        params.put("nickname", profile.getNickname());
        params.put("realName", profile.getRealName());
        params.put("email", profile.getEmail());
        params.put("rating", profile.getRating());
        params.put("completedSessions", profile.getCompletedSessions());
        params.put("avgRawScore", profile.getAvgRawScore());
        params.put("createdAt", support.timestamp(profile.getCreatedAt()));
        params.put("updatedAt", support.timestamp(profile.getUpdatedAt()));
        return support.insertAndReturnId(sql, params);
    }

    public void updateSettings(Long userId, String nickname, String email, LocalDateTime now) {
        String sql = """
            UPDATE student_profiles
            SET nickname = COALESCE(:nickname, nickname),
                email = COALESCE(:email, email),
                updated_at = :updatedAt
            WHERE user_id = :userId
            """;
        Map<String, Object> params = support.newParams();
        params.put("nickname", nickname);
        params.put("email", email);
        params.put("updatedAt", support.timestamp(now));
        params.put("userId", userId);
        support.namedJdbc().update(sql, params);
    }

    public void updateRatingAndStats(Long userId,
                                     BigDecimal rating,
                                     Integer completedSessions,
                                     BigDecimal avgRawScore,
                                     LocalDateTime now) {
        String sql = """
            UPDATE student_profiles
            SET rating = :rating,
                completed_sessions = :completedSessions,
                avg_raw_score = :avgRawScore,
                updated_at = :updatedAt
            WHERE user_id = :userId
            """;
        support.namedJdbc().update(sql, Map.of(
            "rating", rating,
            "completedSessions", completedSessions,
            "avgRawScore", avgRawScore,
            "updatedAt", support.timestamp(now),
            "userId", userId
        ));
    }

    public int migrateLegacyInitialRating(BigDecimal legacyRating, BigDecimal newInitialRating, LocalDateTime now) {
        String sql = """
            UPDATE student_profiles
            SET rating = :newInitialRating,
                updated_at = :updatedAt
            WHERE completed_sessions = 0
              AND rating = :legacyRating
            """;
        return support.namedJdbc().update(sql, Map.of(
            "newInitialRating", newInitialRating,
            "updatedAt", support.timestamp(now),
            "legacyRating", legacyRating
        ));
    }

    public List<Map<String, Object>> pageStudentsByClass(Long classId, String keyword, Integer status, long offset, long limit) {
        StringBuilder sql = new StringBuilder("""
            SELECT sp.user_id AS userId, sp.class_id AS classId, sp.nickname, sp.real_name AS realName,
                   sp.email, sp.rating, sp.completed_sessions AS completedSessions, sp.avg_raw_score AS avgRawScore,
                   u.username, u.status, qs.finished_at AS lastFinishedAt
            FROM student_profiles sp
            JOIN users u ON u.id = sp.user_id
            LEFT JOIN (
                SELECT student_id, MAX(finished_at) AS finished_at
                FROM quiz_sessions
                GROUP BY student_id
            ) qs ON qs.student_id = sp.user_id
            WHERE sp.class_id = :classId
            """);
        Map<String, Object> params = support.newParams();
        params.put("classId", classId);
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.username LIKE :keyword OR sp.nickname LIKE :keyword OR sp.real_name LIKE :keyword)");
            params.put("keyword", "%" + keyword.trim() + "%");
        }
        if (status != null) {
            sql.append(" AND u.status = :status");
            params.put("status", status);
        }
        sql.append(" ORDER BY sp.rating DESC, sp.completed_sessions DESC, sp.user_id ASC LIMIT :offset, :limit");
        params.put("offset", offset);
        params.put("limit", limit);
        return support.namedJdbc().queryForList(sql.toString(), params);
    }

    public long countStudentsByClass(Long classId, String keyword, Integer status) {
        StringBuilder sql = new StringBuilder("""
            SELECT COUNT(*)
            FROM student_profiles sp
            JOIN users u ON u.id = sp.user_id
            WHERE sp.class_id = :classId
            """);
        Map<String, Object> params = support.newParams();
        params.put("classId", classId);
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.username LIKE :keyword OR sp.nickname LIKE :keyword OR sp.real_name LIKE :keyword)");
            params.put("keyword", "%" + keyword.trim() + "%");
        }
        if (status != null) {
            sql.append(" AND u.status = :status");
            params.put("status", status);
        }
        Long result = support.namedJdbc().queryForObject(sql.toString(), params, Long.class);
        return result == null ? 0 : result;
    }

    public Map<String, Object> getStudentBaseDetail(Long userId) {
        String sql = """
            SELECT sp.user_id AS userId, sp.class_id AS classId, c.class_name AS className, c.class_code AS classCode,
                   sp.nickname, sp.real_name AS realName, sp.email, sp.rating, sp.completed_sessions AS completedSessions,
                   sp.avg_raw_score AS avgRawScore, u.username, u.status
            FROM student_profiles sp
            JOIN users u ON u.id = sp.user_id
            JOIN classes c ON c.id = sp.class_id
            WHERE sp.user_id = :userId
            """;
        List<Map<String, Object>> rows = support.namedJdbc().queryForList(sql, Map.of("userId", userId));
        return rows.isEmpty() ? null : rows.get(0);
    }
}
