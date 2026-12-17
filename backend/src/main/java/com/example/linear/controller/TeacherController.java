package com.example.linear.controller;

import com.example.linear.common.ApiResponse;
import com.example.linear.dto.QuestionDto;
import com.example.linear.dto.TeacherDto;
import com.example.linear.security.AuthUser;
import com.example.linear.security.RoleType;
import com.example.linear.security.SecuritySupport;
import com.example.linear.service.QuestionService;
import com.example.linear.service.TeacherService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/teacher")
public class TeacherController {

    private final SecuritySupport securitySupport;
    private final QuestionService questionService;
    private final TeacherService teacherService;

    @PostMapping("/questions/import")
    public ApiResponse<?> importQuestions(@RequestPart("file") MultipartFile file) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.TEACHER, RoleType.ADMIN);
        return ApiResponse.success(questionService.importQuestions(file, authUser.getUserId()));
    }

    @GetMapping("/questions")
    public ApiResponse<?> questions(@RequestParam(required = false) String type,
                                    @RequestParam(required = false) String chapter,
                                    @RequestParam(required = false) Integer difficulty,
                                    @RequestParam(required = false) Integer status,
                                    @RequestParam(defaultValue = "1") long pageNo,
                                    @RequestParam(defaultValue = "20") long pageSize) {
        securitySupport.requireRoles(RoleType.TEACHER, RoleType.ADMIN);
        return ApiResponse.success(questionService.pageQuestions(type, chapter, difficulty, status, pageNo, pageSize));
    }

    @PutMapping("/questions/{id}/status")
    public ApiResponse<?> updateQuestionStatus(@PathVariable Long id,
                                               @Valid @org.springframework.web.bind.annotation.RequestBody QuestionDto.UpdateQuestionStatusRequest request) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.TEACHER, RoleType.ADMIN);
        questionService.updateQuestionStatus(id, request.getStatus(), authUser.getUserId());
        return ApiResponse.success();
    }

    @GetMapping("/question-imports/{batchId}")
    public ApiResponse<?> importDetail(@PathVariable Long batchId) {
        securitySupport.requireRoles(RoleType.TEACHER, RoleType.ADMIN);
        return ApiResponse.success(questionService.getImportBatchDetail(batchId));
    }

    @GetMapping("/classes")
    public ApiResponse<?> classes() {
        AuthUser authUser = securitySupport.requireRoles(RoleType.TEACHER, RoleType.ADMIN);
        return ApiResponse.success(teacherService.listClasses(authUser));
    }

    @GetMapping("/classes/{classId}/students")
    public ApiResponse<?> classStudents(@PathVariable Long classId,
                                        @RequestParam(required = false) String keyword,
                                        @RequestParam(required = false) Integer status,
                                        @RequestParam(defaultValue = "1") long pageNo,
                                        @RequestParam(defaultValue = "20") long pageSize) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.TEACHER, RoleType.ADMIN);
        return ApiResponse.success(teacherService.pageStudents(authUser, classId, keyword, status, pageNo, pageSize));
    }

    @GetMapping("/students/{studentId}/rating")
    public ApiResponse<?> ratingDetail(@PathVariable Long studentId) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.TEACHER, RoleType.ADMIN);
        return ApiResponse.success(teacherService.getStudentRatingDetail(authUser, studentId));
    }

    @GetMapping("/students/{studentId}/sessions/{sessionId}/result")
    public ApiResponse<?> studentSessionResult(@PathVariable Long studentId,
                                               @PathVariable Long sessionId) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.TEACHER, RoleType.ADMIN);
        return ApiResponse.success(teacherService.getStudentSessionResult(authUser, studentId, sessionId));
    }

    @PutMapping("/students/{studentId}/status")
    public ApiResponse<?> updateStudentStatus(@PathVariable Long studentId,
                                              @Valid @org.springframework.web.bind.annotation.RequestBody TeacherDto.UpdateStudentStatusRequest request,
                                              HttpServletRequest httpServletRequest) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.TEACHER, RoleType.ADMIN);
        teacherService.updateStudentStatus(authUser, studentId, request, httpServletRequest.getRemoteAddr());
        return ApiResponse.success();
    }

    @PostMapping("/students/{studentId}/reset-password")
    public ApiResponse<?> resetStudentPassword(@PathVariable Long studentId,
                                               @Valid @org.springframework.web.bind.annotation.RequestBody TeacherDto.ResetPasswordRequest request,
                                               HttpServletRequest httpServletRequest) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.TEACHER, RoleType.ADMIN);
        teacherService.resetStudentPassword(authUser, studentId, request, httpServletRequest.getRemoteAddr());
        return ApiResponse.success();
    }
}
