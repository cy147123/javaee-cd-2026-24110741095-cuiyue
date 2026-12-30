package com.nfmall.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：本地上传文件静态资源映射。
 * 前后端同源部署（页面与接口同在一个 war 的 /nfmall 上下文），因此不开放跨域；
 * 接口鉴权只认 Authorization: Bearer，页面 Cookie 带 SameSite=Lax 且不参与接口鉴权，避免 CSRF 面扩大。
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Value("${nfmall.upload.dir}")
    private String uploadDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // 将 /upload/** 映射到本地磁盘目录（与 OssManager 的 url-prefix 一致）；
        // 磁盘上不存在该文件时回退到 war 内置的默认封面（classpath:upload/）
        registry.addResourceHandler("/upload/**")
                .addResourceLocations(
                        "file:" + (uploadDir.startsWith("./") ? uploadDir.substring(2) : uploadDir) + "/",
                        "classpath:/upload/");
    }
}
