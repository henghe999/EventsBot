package com.example.linear.security;

import com.example.linear.common.BusinessException;
import com.example.linear.common.ErrorCode;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class SecuritySupport {

    public AuthUser requireLogin() {
        AuthUser authUser = AuthContext.get();
        if (authUser == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return authUser;
    }

    public AuthUser requireRoles(RoleType... roles) {
        AuthUser authUser = requireLogin();
        Set<RoleType> allowedRoles = Arrays.stream(roles).collect(Collectors.toSet());
        if (!allowedRoles.contains(authUser.getRole())) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
        return authUser;
    }

    public boolean isAdmin(AuthUser authUser) {
        return authUser != null && authUser.getRole() == RoleType.ADMIN;
    }
}
