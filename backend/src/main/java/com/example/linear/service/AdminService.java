package com.example.linear.service;

import com.example.linear.common.BusinessException;
import com.example.linear.common.ErrorCode;
import com.example.linear.common.PageResponse;
import com.example.linear.dto.AdminDto;
import com.example.linear.entity.ClassRoom;
import com.example.linear.entity.TeacherProfile;
import com.example.linear.entity.User;
import com.example.linear.mapper.ClassRoomMapper;
import com.example.linear.mapper.SystemConfigMapper;
import com.example.linear.mapper.UserMapper;
import com.example.linear.security.AuthUser;
import com.example.linear.security.RoleType;
import com.example.linear.util.PasswordUtil;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final UserMapper userMapper;
    private final ClassRoomMapper classRoomMapper;
    private final SystemConfigService systemConfigService;
    private final AuditLogService auditLogService;
    private final LeaderboardService leaderboardService;

    @Transactional
    public Map<String, Object> createTeacher(AdminDto.CreateTeacherRequest request, AuthUser authUser, String ip) {
        if (userMapper.findByUsername(request.getUsername()).isPresent()) {
            throw new BusinessException(ErrorCode.CONFLICT, "用户名已存在");
        }
        LocalDateTime now = LocalDateTime.now();
        Long teacherId = userMapper.insertUser(
            request.getUsername(),
            PasswordUtil.encode(request.getPassword()),
            RoleType.TEACHER.name(),
            1,
            now
        );
        TeacherProfile teacherProfile = new TeacherProfile();
        teacherProfile.setUserId(teacherId);
        teacherProfile.setNickname(request.getNickname());
        teacherProfile.setCreatedAt(now);
        teacherProfile.setUpdatedAt(now);
        userMapper.insertTeacherProfile(teacherProfile);
        auditLogService.write(authUser.getUserId(), authUser.getRole().name(), "CREATE_TEACHER", "TEACHER", teacherId, request.getUsername(), ip);
        return Map.of("teacherId", teacherId);
    }

    public PageResponse<Map<String, Object>> pageTeachers(String keyword, Integer status, long pageNo, long pageSize) {
        long offset = (pageNo - 1) * pageSize;
        return new PageResponse<>(
            userMapper.pageTeachers(keyword, status, offset, pageSize),
            pageNo,
            pageSize,
            userMapper.countTeachers(keyword, status)
        );
    }

    @Transactional
    public void updateTeacherStatus(Long teacherId,
                                    AdminDto.UpdateTeacherStatusRequest request,
                                    AuthUser authUser,
                                    String ip) {
        User teacher = userMapper.findById(teacherId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "教师不存在"));
        if (!RoleType.TEACHER.name().equals(teacher.getRole())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "目标账号不是教师");
        }
        userMapper.updateStatus(teacherId, request.getStatus(), LocalDateTime.now());
        auditLogService.write(authUser.getUserId(), authUser.getRole().name(), "UPDATE_TEACHER_STATUS", "TEACHER", teacherId, request.getReason(), ip);
    }

    @Transactional
    public Map<String, Object> createClass(AdminDto.CreateClassRequest request, AuthUser authUser, String ip) {
        User teacher = userMapper.findById(request.getTeacherId())
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "教师不存在"));
        if (!RoleType.TEACHER.name().equals(teacher.getRole())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "teacherId 必须是教师账号");
        }
        if (classRoomMapper.findByCode(request.getClassCode()).isPresent()) {
            throw new BusinessException(ErrorCode.CONFLICT, "班级邀请码已存在");
        }
        LocalDateTime now = LocalDateTime.now();
        ClassRoom classRoom = new ClassRoom();
        classRoom.setClassName(request.getClassName());
        classRoom.setClassCode(request.getClassCode());
        classRoom.setTeacherId(request.getTeacherId());
        classRoom.setStatus(1);
        classRoom.setCreatedAt(now);
        classRoom.setUpdatedAt(now);
        Long classId = classRoomMapper.insert(classRoom);
        auditLogService.write(authUser.getUserId(), authUser.getRole().name(), "CREATE_CLASS", "CLASS", classId, request.getClassName(), ip);
        return Map.of("classId", classId);
    }

    @Transactional
    public void updateClass(Long classId, AdminDto.UpdateClassRequest request, AuthUser authUser, String ip) {
        ClassRoom classRoom = classRoomMapper.findById(classId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "班级不存在"));
        User teacher = userMapper.findById(request.getTeacherId())
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "教师不存在"));
        if (!RoleType.TEACHER.name().equals(teacher.getRole())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "teacherId 必须是教师账号");
        }
        classRoom.setClassName(request.getClassName());
        classRoom.setTeacherId(request.getTeacherId());
        classRoom.setStatus(request.getStatus());
        classRoom.setUpdatedAt(LocalDateTime.now());
        classRoomMapper.update(classRoom);
        leaderboardService.invalidateLeaderboard(classId);
        auditLogService.write(authUser.getUserId(), authUser.getRole().name(), "UPDATE_CLASS", "CLASS", classId, request.getClassName(), ip);
    }

    public Map<String, Object> listConfigs() {
        return Map.of("configs", systemConfigService.listConfigs());
    }

    @Transactional
    public void updateConfig(String key, AdminDto.UpdateConfigRequest request, AuthUser authUser, String ip) {
        systemConfigService.updateConfig(key, request.getValue(), authUser.getUserId());
        auditLogService.write(authUser.getUserId(), authUser.getRole().name(), "UPDATE_CONFIG", "CONFIG", null, key + "=" + request.getValue(), ip);
    }
}
