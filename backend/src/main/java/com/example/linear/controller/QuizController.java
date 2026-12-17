package com.example.linear.controller;

import com.example.linear.common.ApiResponse;
import com.example.linear.dto.QuizDto;
import com.example.linear.security.AuthUser;
import com.example.linear.security.RoleType;
import com.example.linear.security.SecuritySupport;
import com.example.linear.service.QuizService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/quiz")
public class QuizController {

    private final QuizService quizService;
    private final SecuritySupport securitySupport;

    @PostMapping("/start")
    public ApiResponse<?> start() {
        AuthUser authUser = securitySupport.requireRoles(RoleType.STUDENT);
        return ApiResponse.success(quizService.startSession(authUser.getUserId()));
    }

    @GetMapping("/sessions/{sessionId}/current")
    public ApiResponse<?> current(@PathVariable Long sessionId) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.STUDENT);
        return ApiResponse.success(quizService.getCurrent(authUser.getUserId(), sessionId));
    }

    @PostMapping("/sessions/{sessionId}/answers")
    public ApiResponse<?> submitAnswer(@PathVariable Long sessionId,
                                       @Valid @RequestBody QuizDto.SubmitAnswerRequest request) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.STUDENT);
        return ApiResponse.success(quizService.submitAnswer(authUser.getUserId(), sessionId, request));
    }

    @PostMapping("/sessions/{sessionId}/finish")
    public ApiResponse<?> finish(@PathVariable Long sessionId) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.STUDENT);
        return ApiResponse.success(quizService.finishSession(authUser.getUserId(), sessionId));
    }

    @GetMapping("/sessions/{sessionId}/result")
    public ApiResponse<?> result(@PathVariable Long sessionId) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.STUDENT);
        return ApiResponse.success(quizService.getResult(authUser.getUserId(), sessionId));
    }

    @GetMapping("/sessions")
    public ApiResponse<?> sessions(@RequestParam(defaultValue = "1") long pageNo,
                                   @RequestParam(defaultValue = "20") long pageSize) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.STUDENT);
        return ApiResponse.success(quizService.pageSessions(authUser.getUserId(), pageNo, pageSize));
    }
}
