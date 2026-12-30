package com.nfmall;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nfmall.common.exception.BizException;
import com.nfmall.common.utils.JwtUtil;
import com.nfmall.entity.User;
import com.nfmall.mapper.UserMapper;
import com.nfmall.model.dto.LoginDTO;
import com.nfmall.model.dto.RegisterDTO;
import com.nfmall.model.vo.LoginVO;
import com.nfmall.model.vo.UserVO;
import com.nfmall.service.impl.UserServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户服务单元测试：注册加密、登录校验、禁用账号、分页脱敏、状态校验
 */
class UserServiceImplTest {

    private UserMapper userMapper;
    private JwtUtil jwtUtil;
    private PasswordEncoder passwordEncoder;
    private UserServiceImpl service;

    @BeforeEach
    void setUp() {
        userMapper = mock(UserMapper.class);
        jwtUtil = mock(JwtUtil.class);
        passwordEncoder = mock(PasswordEncoder.class);
        service = new UserServiceImpl(userMapper, jwtUtil, passwordEncoder);
    }

    @Test
    @DisplayName("注册：密码经 passwordEncoder 加密后入库并签发 token")
    void registerEncodesPassword() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("newuser");
        dto.setPassword("123456");
        dto.setNickname("新用户");
        when(userMapper.selectCount(any())).thenReturn(0L);
        when(passwordEncoder.encode("123456")).thenReturn("$2a$10$encoded");
        doAnswer(invocation -> {
            User u = invocation.getArgument(0);
            u.setId(6L);
            return 1;
        }).when(userMapper).insert(any(User.class));
        when(jwtUtil.generate(6L, "newuser", "USER")).thenReturn("jwt-newuser");

        LoginVO vo = service.register(dto);

        assertEquals(6L, vo.getUserId());
        assertEquals("USER", vo.getRole());
        assertEquals("jwt-newuser", vo.getToken());
        verify(passwordEncoder).encode("123456");
        verify(userMapper).insert(any(User.class));
    }

    @Test
    @DisplayName("注册：用户名已存在抛出 1001")
    void registerDuplicateRejected() {
        RegisterDTO dto = new RegisterDTO();
        dto.setUsername("zhangsan");
        dto.setPassword("123456");
        when(userMapper.selectCount(any())).thenReturn(1L);

        BizException e = assertThrows(BizException.class, () -> service.register(dto));
        assertEquals(1001, e.getCode());
    }

    @Test
    @DisplayName("登录：BCrypt 校验通过返回 token；错误密码与禁用账号被拒")
    void loginChecks() {
        LoginDTO dto = new LoginDTO();
        dto.setUsername("zhangsan");
        dto.setPassword("123456");
        User user = new User();
        user.setId(2L);
        user.setUsername("zhangsan");
        user.setPassword("$2a$10$hash");
        user.setNickname("张三");
        user.setRole("USER");
        user.setStatus(1);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(passwordEncoder.matches("123456", "$2a$10$hash")).thenReturn(true);
        when(jwtUtil.generate(2L, "zhangsan", "USER")).thenReturn("jwt-zhangsan");

        LoginVO vo = service.login(dto);
        assertEquals("jwt-zhangsan", vo.getToken());
        assertEquals("张三", vo.getNickname());

        // 密码错误
        when(passwordEncoder.matches("wrong", "$2a$10$hash")).thenReturn(false);
        dto.setPassword("wrong");
        BizException wrongPwd = assertThrows(BizException.class, () -> service.login(dto));
        assertEquals(1002, wrongPwd.getCode());

        // 用户不存在
        when(userMapper.selectOne(any())).thenReturn(null);
        BizException noUser = assertThrows(BizException.class, () -> service.login(dto));
        assertEquals(1002, noUser.getCode());

        // 禁用账号
        user.setStatus(0);
        when(userMapper.selectOne(any())).thenReturn(user);
        when(passwordEncoder.matches("wrong", "$2a$10$hash")).thenReturn(true);
        BizException disabled = assertThrows(BizException.class, () -> service.login(dto));
        assertEquals(1003, disabled.getCode());
    }

    @Test
    @DisplayName("分页返回 UserVO 且不含密码字段")
    void pageConvertsWithoutPassword() {
        User user = new User();
        user.setId(2L);
        user.setUsername("zhangsan");
        user.setPassword("secret");
        user.setStatus(1);
        Page<User> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(user));
        page.setTotal(1);
        doReturn(page).when(userMapper).selectPage(any(), any());

        IPage<UserVO> result = service.page(1, 10);
        assertEquals(1, result.getRecords().size());
        assertEquals(2L, result.getRecords().get(0).getId());
        assertFalse(result.getRecords().get(0).toString().contains("secret"));
    }

    @Test
    @DisplayName("启停状态：仅允许 0/1，用户不存在返回 404")
    void changeStatusValidates() {
        BizException invalid = assertThrows(BizException.class, () -> service.changeStatus(2L, 2));
        assertEquals(400, invalid.getCode());
        BizException nullStatus = assertThrows(BizException.class, () -> service.changeStatus(2L, null));
        assertEquals(400, nullStatus.getCode());

        when(userMapper.selectById(99L)).thenReturn(null);
        BizException notFound = assertThrows(BizException.class, () -> service.changeStatus(99L, 0));
        assertEquals(404, notFound.getCode());

        User user = new User();
        user.setId(3L);
        user.setStatus(1);
        when(userMapper.selectById(3L)).thenReturn(user);
        service.changeStatus(3L, 0);
        assertEquals(0, user.getStatus());
        verify(userMapper).updateById(user);
    }
}
