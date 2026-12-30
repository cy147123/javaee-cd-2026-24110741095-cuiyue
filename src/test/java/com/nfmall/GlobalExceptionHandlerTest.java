package com.nfmall;

import com.nfmall.common.constant.ResultCode;
import com.nfmall.common.exception.BizException;
import com.nfmall.common.exception.GlobalExceptionHandler;
import com.nfmall.common.result.Result;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BindException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 全局异常处理单元测试：业务异常、参数校验、上传超限、Redis 不可用与兜底
 */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    @DisplayName("业务异常透传 code 与 message")
    void bizException() {
        Result<Void> r = handler.handleBizException(new BizException(ResultCode.STOCK_NOT_ENOUGH));
        assertEquals(2003, r.getCode());
        assertEquals("库存不足", r.getMessage());
        assertNull(r.getData());
    }

    @Test
    @DisplayName("参数校验异常取字段错误消息，无字段错误时返回默认参数错误")
    void validationExceptions() {
        BindingResult bindingResult = mock(BindingResult.class);
        when(bindingResult.getFieldError()).thenReturn(new FieldError("dto", "username", "用户名不能为空"));
        MethodArgumentNotValidException validException =
                new MethodArgumentNotValidException(mock(org.springframework.core.MethodParameter.class), bindingResult);
        Result<Void> r1 = handler.handleValidException(validException);
        assertEquals(400, r1.getCode());
        assertEquals("用户名不能为空", r1.getMessage());

        BindException bindException = new BindException(bindingResult);
        Result<Void> r2 = handler.handleBindException(bindException);
        assertEquals("用户名不能为空", r2.getMessage());

        BindingResult empty = mock(BindingResult.class);
        when(empty.getFieldError()).thenReturn(null);
        Result<Void> r3 = handler.handleBindException(new BindException(empty));
        assertEquals(ResultCode.PARAM_ERROR.getMessage(), r3.getMessage());
    }

    @Test
    @DisplayName("认证/越权/上传超限/Redis 不可用/兜底异常")
    void otherExceptions() {
        assertEquals(401, handler.handleAuthException(new BadCredentialsException("x")).getCode());
        assertEquals(403, handler.handleAccessDenied(new AccessDeniedException("x")).getCode());

        Result<Void> upload = handler.handleMaxUploadSize(new MaxUploadSizeExceededException(1024L));
        assertEquals(400, upload.getCode());
        assertEquals("文件不能超过10MB", upload.getMessage());

        Result<Void> redis = handler.handleRedisUnavailable(new RedisConnectionFailureException("down"));
        assertEquals(503, redis.getCode());
        assertEquals("服务暂不可用，请稍后重试", redis.getMessage());

        Result<Void> timeout = handler.handleRedisUnavailable(new QueryTimeoutException("timeout"));
        assertEquals(503, timeout.getCode());

        Result<Void> fallback = handler.handleException(new IllegalStateException("boom"));
        assertEquals(500, fallback.getCode());
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR.value(), 500);
    }
}
