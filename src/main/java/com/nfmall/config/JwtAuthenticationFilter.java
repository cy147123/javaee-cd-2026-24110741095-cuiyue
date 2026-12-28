package com.nfmall.config;

import com.nfmall.common.utils.AuthCookies;
import com.nfmall.common.utils.JwtUtil;
import com.nfmall.common.utils.UserContext;
import com.nfmall.common.utils.WebRequestUtil;
import io.jsonwebtoken.Claims;
import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * JWT 认证过滤器：
 * - 接口请求（/api/**、/admin/**）只认 Authorization: Bearer {token}
 * - 页面请求（/shop.html、/app.html 等）允许回退读取 HttpOnly Cookie，
 *   使服务端能在页面渲染前统一拦截未登录与越权访问
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        try {
            String token = resolveToken(request);
            if (token != null) {
                Claims claims = jwtUtil.parse(token);
                if (claims != null) {
                    Long userId = claims.get("userId", Long.class);
                    String username = claims.get("username", String.class);
                    String role = claims.get("role", String.class);
                    UserContext.set(userId, username, role);

                    List<SimpleGrantedAuthority> authorities = Collections.singletonList(
                            "ADMIN".equals(role)
                                    ? new SimpleGrantedAuthority("ROLE_ADMIN")
                                    : new SimpleGrantedAuthority("ROLE_USER"));
                    UsernamePasswordAuthenticationToken authentication =
                            new UsernamePasswordAuthenticationToken(username, null, authorities);
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            UserContext.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private String resolveToken(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }
        // Cookie 仅用于页面访问控制，接口不读取 Cookie，避免 CSRF
        if (WebRequestUtil.isPageRequest(request)) {
            return AuthCookies.read(request);
        }
        return null;
    }
}
