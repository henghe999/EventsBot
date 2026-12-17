package com.example.linear.security;

import com.example.linear.util.JsonUtil;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
public class AuthTokenFilter extends OncePerRequestFilter {

    private final JwtTokenService jwtTokenService;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !path.startsWith("/api/v1")
            || path.equals("/api/v1/auth/login")
            || path.equals("/api/v1/auth/register");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String authorization = request.getHeader("Authorization");
        try {
            if (authorization != null && authorization.startsWith("Bearer ")) {
                String token = authorization.substring(7);
                AuthUser authUser = jwtTokenService.parse(token);
                String blacklistKey = "auth:blacklist:" + authUser.getTokenId();
                String sessionKey = "login:token:" + authUser.getTokenId();
                Boolean blacklisted = stringRedisTemplate.hasKey(blacklistKey);
                String sessionValue = stringRedisTemplate.opsForValue().get(sessionKey);
                if (!Boolean.TRUE.equals(blacklisted) && sessionValue != null) {
                    AuthContext.set(authUser);
                    request.setAttribute("authUser", authUser);
                }
            }
            filterChain.doFilter(request, response);
        } catch (Exception ex) {
            filterChain.doFilter(request, response);
        } finally {
            AuthContext.clear();
        }
    }
}
