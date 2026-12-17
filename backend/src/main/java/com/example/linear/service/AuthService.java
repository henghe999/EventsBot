package com.example.linear.service;

import com.example.linear.common.BusinessException;
import com.example.linear.common.ErrorCode;
import com.example.linear.dto.AuthDto;
import com.example.linear.entity.ClassRoom;
import com.example.linear.entity.StudentProfile;
import com.example.linear.entity.TeacherProfile;
import com.example.linear.entity.User;
import com.example.linear.mapper.ClassRoomMapper;
import com.example.linear.mapper.StudentMapper;
import com.example.linear.mapper.UserMapper;
import com.example.linear.security.AuthUser;
import com.example.linear.security.JwtTokenService;
import com.example.linear.security.RoleType;
import com.example.linear.util.JsonUtil;
import com.example.linear.util.PasswordUtil;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserMapper userMapper;
    private final StudentMapper studentMapper;
    private final ClassRoomMapper classRoomMapper;
    private final JwtTokenService jwtTokenService;
    private final StringRedisTemplate stringRedisTemplate;
    private final SystemConfigService systemConfigService;
    private final LeaderboardService leaderboardService;

    @Transactional
    public Map<String, Object> register(AuthDto.RegisterRequest request) {
        if (userMapper.findByUsername(request.getUsername()).isPresent()) {
            throw new BusinessException(ErrorCode.CONFLICT, "用户名已存在");
        }
        ClassRoom classRoom = classRoomMapper.findByCode(request.getClassCode())
            .filter(item -> item.getStatus() == 1)
            .orElseThrow(() -> new BusinessException(ErrorCode.BIZ_RULE, "班级邀请码无效"));
        LocalDateTime now = LocalDateTime.now();
        BigDecimal initialRating = clampRating(systemConfigService.getDecimal("rating.initial"));
        Long userId = userMapper.insertUser(
            request.getUsername(),
            PasswordUtil.encode(request.getPassword()),
            RoleType.STUDENT.name(),
            0,
            now
        );
        StudentProfile profile = new StudentProfile();
        profile.setUserId(userId);
        profile.setClassId(classRoom.getId());
        profile.setNickname(request.getNickname());
        profile.setRating(initialRating);
        profile.setCompletedSessions(0);
        profile.setAvgRawScore(BigDecimal.ZERO);
        profile.setCreatedAt(now);
        profile.setUpdatedAt(now);
        studentMapper.insert(profile);
        leaderboardService.invalidateLeaderboard(classRoom.getId());
        Map<String, Object> data = new HashMap<>();
        data.put("userId", userId);
        data.put("role", RoleType.STUDENT.name());
        data.put("initialRating", initialRating);
        return data;
    }

    private BigDecimal clampRating(BigDecimal rating) {
        BigDecimal min = systemConfigService.getDecimal("rating.min");
        BigDecimal max = systemConfigService.getDecimal("rating.max");
        if (rating.compareTo(min) < 0) {
            return min;
        }
        if (rating.compareTo(max) > 0) {
            return max;
        }
        return rating;
    }

    public Map<String, Object> login(AuthDto.LoginRequest request) {
        User user = userMapper.findByUsername(request.getUsername())
            .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHORIZED, "用户名或密码错误"));
        if (user.getStatus() == null || user.getStatus() != 1) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "账号已禁用");
        }
        if (!PasswordUtil.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "用户名或密码错误");
        }
        String accessToken = jwtTokenService.generateToken(user.getId(), user.getUsername(), RoleType.from(user.getRole()));
        AuthUser authUser = jwtTokenService.parse(accessToken);
        String sessionKey = "login:token:" + authUser.getTokenId();
        stringRedisTemplate.opsForValue().set(sessionKey, JsonUtil.toJson(authUser), Duration.ofSeconds(jwtTokenService.getExpireSeconds()));
        userMapper.updateLastLogin(user.getId(), LocalDateTime.now());

        Map<String, Object> response = new HashMap<>();
        response.put("accessToken", accessToken);
        response.put("expiresIn", jwtTokenService.getExpireSeconds());
        response.put("user", buildProfile(user));
        response.put("defaultRoute", defaultRoute(RoleType.from(user.getRole())));
        return response;
    }

    public void logout(AuthUser authUser) {
        String tokenId = authUser.getTokenId();
        stringRedisTemplate.delete("login:token:" + tokenId);
        stringRedisTemplate.opsForValue().set(
            "auth:blacklist:" + tokenId,
            "1",
            Duration.ofSeconds(jwtTokenService.getExpireSeconds())
        );
    }

    public Map<String, Object> getProfile(AuthUser authUser) {
        User user = userMapper.findById(authUser.getUserId())
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "用户不存在"));
        return buildProfile(user);
    }

    @Transactional
    public void changePassword(AuthUser authUser, AuthDto.ChangePasswordRequest request) {
        User user = userMapper.findById(authUser.getUserId())
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "用户不存在"));
        if (!PasswordUtil.matches(request.getOldPassword(), user.getPasswordHash())) {
            throw new BusinessException(ErrorCode.BAD_REQUEST, "旧密码错误");
        }
        userMapper.updatePassword(user.getId(), PasswordUtil.encode(request.getNewPassword()), 0, LocalDateTime.now());
    }

    public String defaultRoute(RoleType roleType) {
        return switch (roleType) {
            case STUDENT -> "/student/home";
            case TEACHER -> "/teacher/dashboard";
            case ADMIN -> "/admin/dashboard";
        };
    }

    private Map<String, Object> buildProfile(User user) {
        Map<String, Object> profile = new HashMap<>();
        profile.put("userId", user.getId());
        profile.put("username", user.getUsername());
        profile.put("role", user.getRole());
        profile.put("status", user.getStatus());
        profile.put("mustChangePassword", user.getMustChangePassword());
        profile.put("defaultRoute", defaultRoute(RoleType.from(user.getRole())));
        if (RoleType.STUDENT.name().equals(user.getRole())) {
            StudentProfile studentProfile = studentMapper.findByUserId(user.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "学生信息不存在"));
            ClassRoom classRoom = classRoomMapper.findById(studentProfile.getClassId()).orElse(null);
            profile.put("nickname", studentProfile.getNickname());
            profile.put("email", studentProfile.getEmail());
            profile.put("rating", studentProfile.getRating());
            profile.put("classId", studentProfile.getClassId());
            profile.put("className", classRoom == null ? null : classRoom.getClassName());
        } else if (RoleType.TEACHER.name().equals(user.getRole())) {
            TeacherProfile teacherProfile = userMapper.findTeacherProfileByUserId(user.getId())
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "教师信息不存在"));
            profile.put("nickname", teacherProfile.getNickname());
            profile.put("email", teacherProfile.getEmail());
        }
        return profile;
    }
}
