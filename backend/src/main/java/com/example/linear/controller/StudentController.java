package com.example.linear.controller;

import com.example.linear.common.ApiResponse;
import com.example.linear.dto.StudentDto;
import com.example.linear.security.AuthUser;
import com.example.linear.security.RoleType;
import com.example.linear.security.SecuritySupport;
import com.example.linear.service.StudentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/student")
public class StudentController {

    private final StudentService studentService;
    private final SecuritySupport securitySupport;

    @GetMapping("/home")
    public ApiResponse<?> home() {
        AuthUser authUser = securitySupport.requireRoles(RoleType.STUDENT);
        return ApiResponse.success(studentService.getHome(authUser.getUserId()));
    }

    @PutMapping("/settings")
    public ApiResponse<?> updateSettings(@Valid @RequestBody StudentDto.UpdateSettingsRequest request) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.STUDENT);
        return ApiResponse.success(studentService.updateSettings(authUser.getUserId(), request));
    }
}
