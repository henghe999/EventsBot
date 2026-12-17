package com.example.linear.security;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AuthUser {

    private Long userId;
    private String username;
    private RoleType role;
    private String tokenId;
}
