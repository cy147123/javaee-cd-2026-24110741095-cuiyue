package com.nfmall.controller.front;

import com.nfmall.common.result.Result;
import com.nfmall.common.utils.AuthCookies;
import com.nfmall.model.dto.LoginDTO;
import com.nfmall.model.dto.RegisterDTO;
import com.nfmall.model.vo.LoginVO;
import com.nfmall.service.UserService;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 前台 - 注册/登录/退出
 * 登录成功后同时下发 HttpOnly Cookie，用于服务端页面访问控制。
 * 密码处理说明：本控制器只接收请求 DTO 并转交 UserService，不直接写库、不打印日志、不在响应中返回密码；
 * 注册加密（BCrypt encode）与登录校验（BCrypt matches）统一在 UserServiceImpl 完成。
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @Value("${nfmall.jwt.expire-hours:24}")
    private Long expireHours;

    @PostMapping("/register")
    public Result<LoginVO> register(@Valid @RequestBody RegisterDTO dto,
                                    HttpServletRequest request, HttpServletResponse response) {
        return writeLoginCookie(userService.register(dto), request, response);
    }

    @PostMapping("/login")
    public Result<LoginVO> login(@Valid @RequestBody LoginDTO dto,
                                 HttpServletRequest request, HttpServletResponse response) {
        return writeLoginCookie(userService.login(dto), request, response);
    }

    /** 退出登录：清除页面访问 Cookie（前端同时清理 localStorage） */
    @PostMapping("/logout")
    public Result<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        AuthCookies.clear(request, response);
        return Result.success();
    }

    private Result<LoginVO> writeLoginCookie(LoginVO vo, HttpServletRequest request, HttpServletResponse response) {
        AuthCookies.write(request, response, vo.getToken(), expireHours * 3600L);
        return Result.success(vo);
    }
}
