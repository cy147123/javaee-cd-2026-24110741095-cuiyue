package com.nfmall.config;

import com.nfmall.common.constant.ResultCode;
import com.nfmall.common.result.Result;
import com.nfmall.common.utils.JacksonUtil;
import com.nfmall.common.utils.WebRequestUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableGlobalMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Spring Security 5.7 配置（Boot 2.7）：无状态 JWT 认证，统一访问控制：
 * 1. 除登录页与登录所需静态资源外，所有页面与接口都必须先登录；
 * 2. /app.html 与 /admin/** 仅 ADMIN 角色可访问；
 * 3. 页面请求未登录跳回登录页、越权跳回商城前台；接口请求返回真实 401/403 JSON。
 */
@Configuration
@EnableWebSecurity
@EnableGlobalMethodSecurity(prePostEnabled = true)
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // CSRF 关闭说明：接口只认 Authorization: Bearer（不读 Cookie），跨站请求无法伪造该请求头；
                // 页面 HttpOnly Cookie 仅用于页面 GET 导航且 SameSite=Lax，不参与接口鉴权；
                // 且 WebMvcConfig 不开放跨域，故不存在借 Cookie 发起跨站写操作的面（详见安全自查表 A-05）。
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // 登录页及其依赖的静态资源、上传图片、行政区划数据
                        .antMatchers("/index.html", "/css/**", "/js/**", "/upload/**", "/regions/**",
                                "/favicon.ico", "/error").permitAll()
                        // 登录 / 注册 / 退出接口
                        .antMatchers("/api/auth/login", "/api/auth/register", "/api/auth/logout").permitAll()
                        // 后台控制台页面与后台接口仅管理员可访问
                        .antMatchers("/app.html", "/admin/**").hasRole("ADMIN")
                        // 其余业务接口均需登录
                        .antMatchers("/api/**").authenticated()
                        // 其余请求（/、/shop.html 等所有页面）均需登录
                        .anyRequest().authenticated())
                .exceptionHandling(handler -> handler
                        .authenticationEntryPoint(this::handleUnauthenticated)
                        .accessDeniedHandler(this::handleForbidden))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    /** 避免 @Component 过滤器被 Boot 自动注册到 Servlet 链上造成重复执行 */
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(JwtAuthenticationFilter filter) {
        FilterRegistrationBean<JwtAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    /** 未登录：页面跳回登录页，接口返回 HTTP 401 JSON */
    private void handleUnauthenticated(HttpServletRequest request, HttpServletResponse response,
                                       AuthenticationException e) throws IOException {
        if (WebRequestUtil.isPageRequest(request)) {
            response.sendRedirect(request.getContextPath() + "/index.html");
        } else {
            writeJson(response, HttpServletResponse.SC_UNAUTHORIZED, ResultCode.UNAUTHORIZED);
        }
    }

    /** 已登录但无权限（普通用户访问后台）：页面跳回前台并带提示，接口返回 HTTP 403 JSON */
    private void handleForbidden(HttpServletRequest request, HttpServletResponse response,
                                 org.springframework.security.access.AccessDeniedException e) throws IOException {
        if (WebRequestUtil.isPageRequest(request)) {
            response.sendRedirect(request.getContextPath() + "/shop.html?forbidden=1");
        } else {
            writeJson(response, HttpServletResponse.SC_FORBIDDEN, ResultCode.FORBIDDEN);
        }
    }

    private void writeJson(HttpServletResponse response, int status, ResultCode resultCode) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(JacksonUtil.toJson(Result.fail(resultCode)));
    }
}
