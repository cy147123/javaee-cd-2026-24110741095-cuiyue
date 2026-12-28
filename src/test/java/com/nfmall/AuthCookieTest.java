package com.nfmall;

import com.nfmall.controller.front.AuthController;
import com.nfmall.model.dto.LoginDTO;
import com.nfmall.model.vo.LoginVO;
import com.nfmall.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 登录 / 退出接口的页面访问 Cookie 单元测试（不依赖数据库）
 */
class AuthCookieTest {

    private UserService userService;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        userService = mock(UserService.class);
        AuthController controller = new AuthController(userService);
        ReflectionTestUtils.setField(controller, "expireHours", 24L);
        mockMvc = MockMvcBuilders.standaloneSetup(controller).build();
    }

    @Test
    @DisplayName("登录成功返回 token 并下发 HttpOnly 页面访问 Cookie")
    void loginWritesHttpOnlyCookie() throws Exception {
        when(userService.login(any(LoginDTO.class))).thenReturn(LoginVO.builder()
                .userId(2L).username("zhangsan").nickname("张三").role("USER").token("jwt-token").build());

        MvcResult result = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"zhangsan\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andExpect(jsonPath("$.data.token").value("jwt-token"))
                .andReturn();

        String cookie = result.getResponse().getHeader("Set-Cookie");
        assertTrue(cookie != null && cookie.startsWith("NF_TOKEN=jwt-token;")
                        && cookie.contains("Path=/") && cookie.contains("Max-Age=86400")
                        && cookie.contains("HttpOnly") && cookie.contains("SameSite=Lax"),
                "登录响应应下发 NF_TOKEN Cookie，实际为：" + cookie);
    }

    @Test
    @DisplayName("退出登录清除页面访问 Cookie")
    void logoutClearsCookie() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(200))
                .andReturn();

        String cookie = result.getResponse().getHeader("Set-Cookie");
        assertTrue(cookie != null && cookie.startsWith("NF_TOKEN=;")
                        && cookie.contains("Path=/") && cookie.contains("Max-Age=0")
                        && cookie.contains("HttpOnly") && cookie.contains("SameSite=Lax"),
                "退出响应应清除 NF_TOKEN Cookie，实际为：" + cookie);
    }
}
