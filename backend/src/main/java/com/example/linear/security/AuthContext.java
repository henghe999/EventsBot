package com.example.linear.security;

public final class AuthContext {

    private static final ThreadLocal<AuthUser> AUTH_HOLDER = new ThreadLocal<>();

    private AuthContext() {
    }

    public static void set(AuthUser authUser) {
        AUTH_HOLDER.set(authUser);
    }

    public static AuthUser get() {
        return AUTH_HOLDER.get();
    }

    public static void clear() {
        AUTH_HOLDER.remove();
    }
}
