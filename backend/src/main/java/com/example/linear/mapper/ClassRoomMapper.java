package com.example.linear.mapper;

import com.example.linear.entity.ClassRoom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ClassRoomMapper {

    private final BaseMapperSupport support;

    public Optional<ClassRoom> findById(Long classId) {
        String sql = "SELECT * FROM classes WHERE id = :id";
        return support.namedJdbc()
            .query(sql, Map.of("id", classId), support.rowMapper(ClassRoom.class))
            .stream()
            .findFirst();
    }

    public Optional<ClassRoom> findByCode(String classCode) {
        String sql = "SELECT * FROM classes WHERE class_code = :classCode";
        return support.namedJdbc()
            .query(sql, Map.of("classCode", classCode), support.rowMapper(ClassRoom.class))
            .stream()
            .findFirst();
    }

    public Long insert(ClassRoom classRoom) {
        String sql = """
            INSERT INTO classes(class_name, class_code, teacher_id, status, created_at, updated_at)
            VALUES(:className, :classCode, :teacherId, :status, :createdAt, :updatedAt)
            """;
        Map<String, Object> params = Map.of(
            "className", classRoom.getClassName(),
            "classCode", classRoom.getClassCode(),
            "teacherId", classRoom.getTeacherId(),
            "status", classRoom.getStatus(),
            "createdAt", support.timestamp(classRoom.getCreatedAt()),
            "updatedAt", support.timestamp(classRoom.getUpdatedAt())
        );
        return support.insertAndReturnId(sql, params);
    }

    public void update(ClassRoom classRoom) {
        String sql = """
            UPDATE classes
            SET class_name = :className, teacher_id = :teacherId, status = :status, updated_at = :updatedAt
            WHERE id = :id
            """;
        support.namedJdbc().update(sql, Map.of(
            "className", classRoom.getClassName(),
            "teacherId", classRoom.getTeacherId(),
            "status", classRoom.getStatus(),
            "updatedAt", support.timestamp(classRoom.getUpdatedAt()),
            "id", classRoom.getId()
        ));
    }

    public List<Map<String, Object>> listByTeacher(Long teacherId) {
        String sql = """
            SELECT c.id, c.class_name AS className, c.class_code AS classCode,
                   c.teacher_id AS teacherId, c.status, c.created_at AS createdAt,
                   c.updated_at AS updatedAt, tp.nickname AS teacherNickname
            FROM classes c
            LEFT JOIN teacher_profiles tp ON tp.user_id = c.teacher_id
            WHERE c.teacher_id = :teacherId
            ORDER BY c.id DESC
            """;
        return support.namedJdbc().queryForList(sql, Map.of("teacherId", teacherId));
    }

    public List<Map<String, Object>> listAll() {
        String sql = """
            SELECT c.id, c.class_name AS className, c.class_code AS classCode,
                   c.teacher_id AS teacherId, c.status, c.created_at AS createdAt,
                   c.updated_at AS updatedAt, tp.nickname AS teacherNickname
            FROM classes c
            LEFT JOIN teacher_profiles tp ON tp.user_id = c.teacher_id
            ORDER BY c.id DESC
            """;
        return support.namedJdbc().queryForList(sql, Map.of());
    }

    public void ensureExists(Long classId) {
        if (findById(classId).isEmpty()) {
            throw new IllegalStateException("class not found");
        }
    }
}
