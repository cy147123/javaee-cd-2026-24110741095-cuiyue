package com.nfmall.common.utils;

import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 登录状态 Cookie：仅用于服务端页面访问控制（/shop.html、/app.html 等），
 * 接口鉴权仍依赖 Authorization: Bearer，避免 Cookie 带来的 CSRF 面扩大。
 * 手动拼 Set-Cookie 以兼容 Tomcat 8.5（Servlet 3.1 的 Cookie 没有 setAttribute）。
 */
public final class AuthCookies {

    public static final String NAME = "NF_TOKEN";

    private AuthCookies() {
    }

    /** 写入登录 Cookie（HttpOnly，路径限定在应用上下文内） */
    public static void write(HttpServletRequest request, HttpServletResponse response,
                             String token, long maxAgeSeconds) {
        String path = cookiePath(request);
        response.addHeader("Set-Cookie", NAME + "=" + token + "; Path=" + path
                + "; Max-Age=" + maxAgeSeconds + "; HttpOnly; SameSite=Lax");
    }

    /** 清除登录 Cookie */
    public static void clear(HttpServletRequest request, HttpServletResponse response) {
        String path = cookiePath(request);
        response.addHeader("Set-Cookie", NAME + "=; Path=" + path
                + "; Max-Age=0; HttpOnly; SameSite=Lax");
    }

    /** 读取登录 Cookie，不存在返回 null */
    public static String read(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (NAME.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private static String cookiePath(HttpServletRequest request) {
        String ctx = request.getContextPath();
        return (ctx == null || ctx.isEmpty()) ? "/" : ctx;
    }
}
