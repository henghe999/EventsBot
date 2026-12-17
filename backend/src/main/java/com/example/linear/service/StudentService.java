package com.example.linear.service;

import com.example.linear.common.BusinessException;
import com.example.linear.common.ErrorCode;
import com.example.linear.dto.StudentDto;
import com.example.linear.entity.StudentProfile;
import com.example.linear.mapper.QuizMapper;
import com.example.linear.mapper.StudentMapper;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class StudentService {

    private final StudentMapper studentMapper;
    private final QuizMapper quizMapper;
    private final LeaderboardService leaderboardService;

    public Map<String, Object> getHome(Long userId) {
        StudentProfile profile = studentMapper.findByUserId(userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "学生不存在"));
        Map<String, Object> home = new HashMap<>();
        home.put("rating", profile.getRating());
        home.put("recentSession", quizMapper.findLatestCompletedSession(userId));
        home.put("rankSummary", leaderboardService.getRankSummary(profile));
        return home;
    }

    @Transactional
    public Map<String, Object> updateSettings(Long userId, StudentDto.UpdateSettingsRequest request) {
        StudentProfile profile = studentMapper.findByUserId(userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "学生不存在"));
        studentMapper.updateSettings(userId, request.getNickname(), request.getEmail(), LocalDateTime.now());
        Map<String, Object> detail = studentMapper.getStudentBaseDetail(userId);
        if (detail == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学生不存在");
        }
        leaderboardService.invalidateLeaderboard(profile.getClassId());
        Map<String, Object> response = new HashMap<>();
        response.put("profile", detail);
        return response;
    }
}
