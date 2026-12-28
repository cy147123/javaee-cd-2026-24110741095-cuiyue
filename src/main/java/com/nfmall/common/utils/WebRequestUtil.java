package com.nfmall.common.utils;

import javax.servlet.http.HttpServletRequest;

/**
 * 请求类型判断：区分页面请求（需要登录/角色页网关）与接口请求（返回 JSON）
 */
public final class WebRequestUtil {

    private WebRequestUtil() {
    }

    /** 接口请求：/api/** 或 /admin/**；其余视为页面/静态资源请求 */
    public static boolean isApiRequest(HttpServletRequest request) {
        String path = request.getRequestURI();
        String ctx = request.getContextPath();
        if (ctx != null && !ctx.isEmpty() && path.startsWith(ctx)) {
            path = path.substring(ctx.length());
        }
        return path.equals("/api") || path.startsWith("/api/")
                || path.equals("/admin") || path.startsWith("/admin/");
    }

    public static boolean isPageRequest(HttpServletRequest request) {
        return !isApiRequest(request);
    }
}
