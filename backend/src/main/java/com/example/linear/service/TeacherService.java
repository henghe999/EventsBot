package com.example.linear.service;

import com.example.linear.common.BusinessException;
import com.example.linear.common.ErrorCode;
import com.example.linear.common.PageResponse;
import com.example.linear.dto.TeacherDto;
import com.example.linear.entity.ClassRoom;
import com.example.linear.entity.User;
import com.example.linear.mapper.ClassRoomMapper;
import com.example.linear.mapper.QuizMapper;
import com.example.linear.mapper.StudentMapper;
import com.example.linear.mapper.UserMapper;
import com.example.linear.security.AuthUser;
import com.example.linear.security.RoleType;
import com.example.linear.util.PasswordUtil;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TeacherService {

    private final ClassRoomMapper classRoomMapper;
    private final StudentMapper studentMapper;
    private final QuizMapper quizMapper;
    private final UserMapper userMapper;
    private final AuditLogService auditLogService;
    private final LeaderboardService leaderboardService;
    private final QuizService quizService;

    public Map<String, Object> listClasses(AuthUser authUser) {
        List<Map<String, Object>> classes = authUser.getRole() == RoleType.ADMIN
            ? classRoomMapper.listAll()
            : classRoomMapper.listByTeacher(authUser.getUserId());
        return Map.of("classes", classes);
    }

    public PageResponse<Map<String, Object>> pageStudents(AuthUser authUser,
                                                          Long classId,
                                                          String keyword,
                                                          Integer status,
                                                          long pageNo,
                                                          long pageSize) {
        assertClassAccess(authUser, classId);
        long offset = (pageNo - 1) * pageSize;
        return new PageResponse<>(
            studentMapper.pageStudentsByClass(classId, keyword, status, offset, pageSize),
            pageNo,
            pageSize,
            studentMapper.countStudentsByClass(classId, keyword, status)
        );
    }

    public Map<String, Object> getStudentRatingDetail(AuthUser authUser, Long studentId) {
        Map<String, Object> baseDetail = studentMapper.getStudentBaseDetail(studentId);
        if (baseDetail == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在");
        }
        assertStudentAccess(authUser, ((Number) baseDetail.get("classId")).longValue());

        Map<String, Object> data = new HashMap<>();
        data.put("profile", baseDetail);
        data.put("ratingHistory", quizMapper.listRatingHistory(studentId, 20));
        data.put("sessions", quizMapper.listRecentSessions(studentId, 10));
        data.put("chapterStats", quizMapper.listChapterAccuracy(studentId));
        return data;
    }

    public Map<String, Object> getStudentSessionResult(AuthUser authUser, Long studentId, Long sessionId) {
        Map<String, Object> baseDetail = studentMapper.getStudentBaseDetail(studentId);
        if (baseDetail == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在");
        }
        assertStudentAccess(authUser, ((Number) baseDetail.get("classId")).longValue());
        return quizService.getResult(studentId, sessionId);
    }

    @Transactional
    public void updateStudentStatus(AuthUser authUser,
                                    Long studentId,
                                    TeacherDto.UpdateStudentStatusRequest request,
                                    String ip) {
        Map<String, Object> baseDetail = studentMapper.getStudentBaseDetail(studentId);
        if (baseDetail == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在");
        }
        assertStudentAccess(authUser, ((Number) baseDetail.get("classId")).longValue());
        userMapper.updateStatus(studentId, request.getStatus(), LocalDateTime.now());
        leaderboardService.invalidateLeaderboard(((Number) baseDetail.get("classId")).longValue());
        auditLogService.write(
            authUser.getUserId(),
            authUser.getRole().name(),
            "UPDATE_STUDENT_STATUS",
            "STUDENT",
            studentId,
            request.getReason(),
            ip
        );
    }

    @Transactional
    public void resetStudentPassword(AuthUser authUser,
                                     Long studentId,
                                     TeacherDto.ResetPasswordRequest request,
                                     String ip) {
        Map<String, Object> baseDetail = studentMapper.getStudentBaseDetail(studentId);
        if (baseDetail == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在");
        }
        assertStudentAccess(authUser, ((Number) baseDetail.get("classId")).longValue());
        userMapper.updatePassword(studentId, PasswordUtil.encode(request.getNewPassword()), 0, LocalDateTime.now());
        auditLogService.write(
            authUser.getUserId(),
            authUser.getRole().name(),
            "RESET_STUDENT_PASSWORD",
            "STUDENT",
            studentId,
            "重置学生密码",
            ip
        );
    }

    private void assertClassAccess(AuthUser authUser, Long classId) {
        if (authUser.getRole() == RoleType.ADMIN) {
            return;
        }
        ClassRoom classRoom = classRoomMapper.findById(classId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "班级不存在"));
        if (!classRoom.getTeacherId().equals(authUser.getUserId())) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权限访问该班级");
        }
    }

    private void assertStudentAccess(AuthUser authUser, Long classId) {
        if (authUser.getRole() == RoleType.ADMIN) {
            return;
        }
        assertClassAccess(authUser, classId);
    }
}
