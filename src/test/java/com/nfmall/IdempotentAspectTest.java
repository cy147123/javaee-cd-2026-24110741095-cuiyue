package com.nfmall;

import com.nfmall.common.annotation.Idempotent;
import com.nfmall.common.aspect.IdempotentAspect;
import com.nfmall.common.exception.BizException;
import com.nfmall.common.utils.UserContext;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 幂等切面单元测试（不依赖真实 Redis，使用 Mockito 模拟 SETNX 结果）
 */
class IdempotentAspectTest {

    private StringRedisTemplate redisTemplate;
    private ValueOperations<String, String> valueOps;
    private IdempotentAspect aspect;
    private ProceedingJoinPoint joinPoint;
    private MockHttpServletRequest request;
    private Idempotent annotation;

    @BeforeEach
    void setUp() throws Throwable {
        redisTemplate = mock(StringRedisTemplate.class);
        valueOps = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOps);
        aspect = new IdempotentAspect(redisTemplate);
        joinPoint = mock(ProceedingJoinPoint.class);
        when(joinPoint.proceed()).thenReturn("ok");
        request = new MockHttpServletRequest();
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        UserContext.set(2L, "zhangsan", "USER");
        annotation = IdempotentAspectTest.class.getDeclaredMethod("dummy").getAnnotation(Idempotent.class);
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
        UserContext.clear();
    }

    @Idempotent
    void dummy() {
    }

    @Test
    @DisplayName("未携带幂等令牌时直接放行")
    void proceedWithoutToken() throws Throwable {
        Object result = aspect.around(joinPoint, annotation);
        assertEquals("ok", result);
        verify(valueOps, never()).setIfAbsent(any(), any(), any(Duration.class));
    }

    @Test
    @DisplayName("首次提交写入幂等键并放行")
    void firstSubmitProceeds() throws Throwable {
        request.addHeader("X-Idempotent-Token", "tk-1");
        when(valueOps.setIfAbsent(eq("idempotent:2:tk-1"), eq("1"), any(Duration.class))).thenReturn(true);
        Object result = aspect.around(joinPoint, annotation);
        assertEquals("ok", result);
        verify(joinPoint).proceed();
    }

    @Test
    @DisplayName("重复提交抛出 4290 业务异常")
    void duplicateSubmitRejected() {
        request.addHeader("X-Idempotent-Token", "tk-1");
        when(valueOps.setIfAbsent(eq("idempotent:2:tk-1"), eq("1"), any(Duration.class))).thenReturn(false);
        BizException e = assertThrows(BizException.class, () -> aspect.around(joinPoint, annotation));
        assertEquals(4290, e.getCode());
    }

    @Test
    @DisplayName("无请求上下文时直接放行")
    void proceedWithoutRequestContext() throws Throwable {
        RequestContextHolder.resetRequestAttributes();
        Object result = aspect.around(joinPoint, annotation);
        assertEquals("ok", result);
    }
}
