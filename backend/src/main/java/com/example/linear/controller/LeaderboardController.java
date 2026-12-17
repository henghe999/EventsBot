package com.example.linear.controller;

import com.example.linear.common.ApiResponse;
import com.example.linear.security.AuthUser;
import com.example.linear.security.SecuritySupport;
import com.example.linear.service.LeaderboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/leaderboard")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;
    private final SecuritySupport securitySupport;

    @GetMapping("/global")
    public ApiResponse<?> global(@RequestParam(defaultValue = "1") long pageNo,
                                 @RequestParam(defaultValue = "20") long pageSize) {
        securitySupport.requireLogin();
        return ApiResponse.success(leaderboardService.getGlobalLeaderboard(pageNo, pageSize));
    }

    @GetMapping("/class/{classId}")
    public ApiResponse<?> classLeaderboard(@PathVariable Long classId,
                                           @RequestParam(defaultValue = "1") long pageNo,
                                           @RequestParam(defaultValue = "20") long pageSize) {
        AuthUser authUser = securitySupport.requireLogin();
        return ApiResponse.success(leaderboardService.getClassLeaderboard(authUser, classId, pageNo, pageSize));
    }
}
