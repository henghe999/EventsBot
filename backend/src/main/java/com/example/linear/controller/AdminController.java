package com.example.linear.controller;

import com.example.linear.common.ApiResponse;
import com.example.linear.dto.AdminDto;
import com.example.linear.security.AuthUser;
import com.example.linear.security.RoleType;
import com.example.linear.security.SecuritySupport;
import com.example.linear.service.AdminService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final SecuritySupport securitySupport;
    private final AdminService adminService;

    @PostMapping("/teachers")
    public ApiResponse<?> createTeacher(@Valid @RequestBody AdminDto.CreateTeacherRequest request,
                                        HttpServletRequest httpServletRequest) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.ADMIN);
        return ApiResponse.success(adminService.createTeacher(request, authUser, httpServletRequest.getRemoteAddr()));
    }

    @GetMapping("/teachers")
    public ApiResponse<?> teachers(@RequestParam(required = false) String keyword,
                                   @RequestParam(required = false) Integer status,
                                   @RequestParam(defaultValue = "1") long pageNo,
                                   @RequestParam(defaultValue = "20") long pageSize) {
        securitySupport.requireRoles(RoleType.ADMIN);
        return ApiResponse.success(adminService.pageTeachers(keyword, status, pageNo, pageSize));
    }

    @PutMapping("/teachers/{teacherId}/status")
    public ApiResponse<?> updateTeacherStatus(@PathVariable Long teacherId,
                                              @Valid @RequestBody AdminDto.UpdateTeacherStatusRequest request,
                                              HttpServletRequest httpServletRequest) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.ADMIN);
        adminService.updateTeacherStatus(teacherId, request, authUser, httpServletRequest.getRemoteAddr());
        return ApiResponse.success();
    }

    @PostMapping("/classes")
    public ApiResponse<?> createClass(@Valid @RequestBody AdminDto.CreateClassRequest request,
                                      HttpServletRequest httpServletRequest) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.ADMIN);
        return ApiResponse.success(adminService.createClass(request, authUser, httpServletRequest.getRemoteAddr()));
    }

    @PutMapping("/classes/{classId}")
    public ApiResponse<?> updateClass(@PathVariable Long classId,
                                      @Valid @RequestBody AdminDto.UpdateClassRequest request,
                                      HttpServletRequest httpServletRequest) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.ADMIN);
        adminService.updateClass(classId, request, authUser, httpServletRequest.getRemoteAddr());
        return ApiResponse.success();
    }

    @GetMapping("/configs")
    public ApiResponse<?> configs() {
        securitySupport.requireRoles(RoleType.ADMIN);
        return ApiResponse.success(adminService.listConfigs());
    }

    @PutMapping("/configs/{key}")
    public ApiResponse<?> updateConfig(@PathVariable String key,
                                       @Valid @RequestBody AdminDto.UpdateConfigRequest request,
                                       HttpServletRequest httpServletRequest) {
        AuthUser authUser = securitySupport.requireRoles(RoleType.ADMIN);
        adminService.updateConfig(key, request, authUser, httpServletRequest.getRemoteAddr());
        return ApiResponse.success();
    }
}
