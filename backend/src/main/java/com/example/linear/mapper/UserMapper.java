package com.example.linear.mapper;

import com.example.linear.entity.TeacherProfile;
import com.example.linear.entity.User;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class UserMapper {

    private final BaseMapperSupport support;

    public Optional<User> findById(Long userId) {
        String sql = "SELECT * FROM users WHERE id = :id";
        return support.namedJdbc()
            .query(sql, Map.of("id", userId), support.rowMapper(User.class))
            .stream()
            .findFirst();
    }

    public Optional<User> findByUsername(String username) {
        String sql = "SELECT * FROM users WHERE username = :username";
        return support.namedJdbc()
            .query(sql, Map.of("username", username), support.rowMapper(User.class))
            .stream()
            .findFirst();
    }

    public Long insertUser(String username, String passwordHash, String role, int mustChangePassword, LocalDateTime now) {
        String sql = """
            INSERT INTO users(username, password_hash, role, status, must_change_password, created_at, updated_at)
            VALUES(:username, :passwordHash, :role, 1, :mustChangePassword, :createdAt, :updatedAt)
            """;
        Map<String, Object> params = Map.of(
            "username", username,
            "passwordHash", passwordHash,
            "role", role,
            "mustChangePassword", mustChangePassword,
            "createdAt", support.timestamp(now),
            "updatedAt", support.timestamp(now)
        );
        return support.insertAndReturnId(sql, params);
    }

    public void updateLastLogin(Long userId, LocalDateTime loginTime) {
        String sql = "UPDATE users SET last_login_at = :lastLoginAt, updated_at = :updatedAt WHERE id = :id";
        support.namedJdbc().update(sql, Map.of(
            "lastLoginAt", support.timestamp(loginTime),
            "updatedAt", support.timestamp(loginTime),
            "id", userId
        ));
    }

    public void updatePassword(Long userId, String passwordHash, int mustChangePassword, LocalDateTime now) {
        String sql = """
            UPDATE users
            SET password_hash = :passwordHash, must_change_password = :mustChangePassword, updated_at = :updatedAt
            WHERE id = :id
            """;
        support.namedJdbc().update(sql, Map.of(
            "passwordHash", passwordHash,
            "mustChangePassword", mustChangePassword,
            "updatedAt", support.timestamp(now),
            "id", userId
        ));
    }

    public void updateStatus(Long userId, int status, LocalDateTime now) {
        String sql = "UPDATE users SET status = :status, updated_at = :updatedAt WHERE id = :id";
        support.namedJdbc().update(sql, Map.of(
            "status", status,
            "updatedAt", support.timestamp(now),
            "id", userId
        ));
    }

    public Long insertTeacherProfile(TeacherProfile profile) {
        String sql = """
            INSERT INTO teacher_profiles(user_id, nickname, real_name, email, created_at, updated_at)
            VALUES(:userId, :nickname, :realName, :email, :createdAt, :updatedAt)
            """;
        Map<String, Object> params = support.newParams();
        params.put("userId", profile.getUserId());
        params.put("nickname", profile.getNickname());
        params.put("realName", profile.getRealName());
        params.put("email", profile.getEmail());
        params.put("createdAt", support.timestamp(profile.getCreatedAt()));
        params.put("updatedAt", support.timestamp(profile.getUpdatedAt()));
        return support.insertAndReturnId(sql, params);
    }

    public Optional<TeacherProfile> findTeacherProfileByUserId(Long userId) {
        String sql = "SELECT * FROM teacher_profiles WHERE user_id = :userId";
        return support.namedJdbc()
            .query(sql, Map.of("userId", userId), support.rowMapper(TeacherProfile.class))
            .stream()
            .findFirst();
    }

    public List<Map<String, Object>> pageTeachers(String keyword, Integer status, long offset, long limit) {
        StringBuilder sql = new StringBuilder("""
            SELECT u.id, u.username, u.status, u.must_change_password, u.last_login_at,
                   tp.nickname, tp.real_name, tp.email
            FROM users u
            LEFT JOIN teacher_profiles tp ON tp.user_id = u.id
            WHERE u.role = 'TEACHER'
            """);
        Map<String, Object> params = support.newParams();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.username LIKE :keyword OR tp.nickname LIKE :keyword OR tp.real_name LIKE :keyword)");
            params.put("keyword", "%" + keyword.trim() + "%");
        }
        if (status != null) {
            sql.append(" AND u.status = :status");
            params.put("status", status);
        }
        sql.append(" ORDER BY u.id DESC LIMIT :offset, :limit");
        params.put("offset", offset);
        params.put("limit", limit);
        return support.namedJdbc().queryForList(sql.toString(), params);
    }

    public long countTeachers(String keyword, Integer status) {
        StringBuilder sql = new StringBuilder("""
            SELECT COUNT(*)
            FROM users u
            LEFT JOIN teacher_profiles tp ON tp.user_id = u.id
            WHERE u.role = 'TEACHER'
            """);
        Map<String, Object> params = support.newParams();
        if (keyword != null && !keyword.isBlank()) {
            sql.append(" AND (u.username LIKE :keyword OR tp.nickname LIKE :keyword OR tp.real_name LIKE :keyword)");
            params.put("keyword", "%" + keyword.trim() + "%");
        }
        if (status != null) {
            sql.append(" AND u.status = :status");
            params.put("status", status);
        }
        Long result = support.namedJdbc().queryForObject(sql.toString(), params, Long.class);
        return result == null ? 0 : result;
    }
}
