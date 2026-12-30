package com.nfmall;

import com.nfmall.common.utils.JwtUtil;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * JWT 工具单元测试：签发与解析、非法 token 返回 null
 */
class JwtUtilTest {

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        ReflectionTestUtils.setField(jwtUtil, "secret", "nfmall-test-secret-key-0123456789abcdef0123456789");
        ReflectionTestUtils.setField(jwtUtil, "expireHours", 2L);
    }

    @Test
    @DisplayName("签发后解析可还原 userId、username、role")
    void generateAndParse() {
        String token = jwtUtil.generate(2L, "zhangsan", "USER");
        assertNotNull(token);

        Claims claims = jwtUtil.parse(token);
        assertNotNull(claims);
        assertEquals("zhangsan", claims.getSubject());
        assertEquals("zhangsan", claims.get("username"));
        assertEquals("USER", claims.get("role"));
        assertEquals(2L, ((Number) claims.get("userId")).longValue());
    }

    @Test
    @DisplayName("非法 token 解析返回 null")
    void invalidTokenReturnsNull() {
        assertNull(jwtUtil.parse("not-a-jwt"));
        assertNull(jwtUtil.parse(""));
    }
}
