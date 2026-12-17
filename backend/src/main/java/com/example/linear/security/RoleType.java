package com.example.linear.security;

public enum RoleType {
    STUDENT,
    TEACHER,
    ADMIN;

    public static RoleType from(String value) {
        return RoleType.valueOf(value.toUpperCase());
    }
}
