package com.example.linear.service;

import com.example.linear.common.BusinessException;
import com.example.linear.common.ErrorCode;
import com.example.linear.common.PageResponse;
import com.example.linear.entity.ClassRoom;
import com.example.linear.entity.StudentProfile;
import com.example.linear.mapper.ClassRoomMapper;
import com.example.linear.mapper.LeaderboardMapper;
import com.example.linear.mapper.StudentMapper;
import com.example.linear.security.AuthUser;
import com.example.linear.security.RoleType;
import com.example.linear.util.JsonUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class LeaderboardService {

    private final LeaderboardMapper leaderboardMapper;
    private final StudentMapper studentMapper;
    private final ClassRoomMapper classRoomMapper;
    private final StringRedisTemplate stringRedisTemplate;

    public PageResponse<Map<String, Object>> getGlobalLeaderboard(long pageNo, long pageSize) {
        String cacheKey = "rank:global:" + pageNo + ":" + pageSize;
        PageResponse<Map<String, Object>> cached = readCachedLeaderboard(cacheKey);
        if (cached != null) {
            return cached;
        }
        long offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> rows = decorateRanks(leaderboardMapper.pageGlobal(offset, pageSize), offset);
        PageResponse<Map<String, Object>> response = new PageResponse<>(rows, pageNo, pageSize, leaderboardMapper.countGlobal());
        stringRedisTemplate.opsForValue().set(cacheKey, JsonUtil.toJson(response), Duration.ofMinutes(5));
        return response;
    }

    public PageResponse<Map<String, Object>> getClassLeaderboard(AuthUser authUser, Long classId, long pageNo, long pageSize) {
        assertClassAccess(authUser, classId);
        String cacheKey = "rank:class:" + classId + ":" + pageNo + ":" + pageSize;
        PageResponse<Map<String, Object>> cached = readCachedLeaderboard(cacheKey);
        if (cached != null) {
            return cached;
        }
        long offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> rows = decorateRanks(leaderboardMapper.pageByClass(classId, offset, pageSize), offset);
        PageResponse<Map<String, Object>> response = new PageResponse<>(rows, pageNo, pageSize, leaderboardMapper.countByClass(classId));
        stringRedisTemplate.opsForValue().set(cacheKey, JsonUtil.toJson(response), Duration.ofMinutes(5));
        return response;
    }

    public Map<String, Object> getRankSummary(StudentProfile profile) {
        long globalRank = leaderboardMapper.calculateGlobalRank(profile.getUserId(), profile.getRating(), profile.getCompletedSessions());
        long classRank = leaderboardMapper.calculateClassRank(profile.getClassId(), profile.getUserId(), profile.getRating(), profile.getCompletedSessions());
        Map<String, Object> summary = new HashMap<>();
        summary.put("globalRank", globalRank);
        summary.put("classRank", classRank);
        return summary;
    }

    private PageResponse<Map<String, Object>> readCachedLeaderboard(String cacheKey) {
        String cached = stringRedisTemplate.opsForValue().get(cacheKey);
        if (cached == null || cached.isBlank()) {
            return null;
        }
        try {
            return JsonUtil.fromJson(cached, new TypeReference<PageResponse<Map<String, Object>>>() {
            });
        } catch (IllegalStateException ex) {
            stringRedisTemplate.delete(cacheKey);
            return null;
        }
    }

    public void invalidateLeaderboard(Long classId) {
        deleteByPattern("rank:global:*");
        if (classId != null) {
            deleteByPattern("rank:class:" + classId + ":*");
        }
    }

    public void invalidateAllLeaderboards() {
        deleteByPattern("rank:*");
    }

    public void assertClassAccess(AuthUser authUser, Long classId) {
        if (authUser.getRole() == RoleType.ADMIN) {
            return;
        }
        if (authUser.getRole() == RoleType.TEACHER) {
            ClassRoom classRoom = classRoomMapper.findById(classId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "班级不存在"));
            if (!classRoom.getTeacherId().equals(authUser.getUserId())) {
                throw new BusinessException(ErrorCode.FORBIDDEN, "无权限查看该班级榜单");
            }
            return;
        }
        StudentProfile studentProfile = studentMapper.findByUserId(authUser.getUserId())
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "学生不存在"));
        if (!studentProfile.getClassId().equals(classId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN, "无权限查看该班级榜单");
        }
    }

    private List<Map<String, Object>> decorateRanks(List<Map<String, Object>> rows, long offset) {
        List<Map<String, Object>> decorated = new ArrayList<>();
        for (int index = 0; index < rows.size(); index++) {
            Map<String, Object> row = new HashMap<>(rows.get(index));
            row.put("rank", offset + index + 1);
            decorated.add(row);
        }
        return decorated;
    }

    private void deleteByPattern(String pattern) {
        Set<String> keys = stringRedisTemplate.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            stringRedisTemplate.delete(keys);
        }
    }
}
