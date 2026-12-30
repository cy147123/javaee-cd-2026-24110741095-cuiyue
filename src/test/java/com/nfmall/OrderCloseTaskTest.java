package com.nfmall;

import com.nfmall.entity.NfOrder;
import com.nfmall.manager.MqProducer;
import com.nfmall.manager.RedisManager;
import com.nfmall.service.OrderService;
import com.nfmall.task.OrderCloseTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 订单关单任务与延迟消息生产者单元测试
 */
class OrderCloseTaskTest {

    private RedisManager redisManager;
    private OrderService orderService;
    private OrderCloseTask task;

    @BeforeEach
    void setUp() {
        redisManager = mock(RedisManager.class);
        orderService = mock(OrderService.class);
        task = new OrderCloseTask(redisManager, orderService);
    }

    private NfOrder order(String orderNo) {
        NfOrder order = new NfOrder();
        order.setOrderNo(orderNo);
        return order;
    }

    @Test
    @DisplayName("延迟队列消费：到期消息逐个关单，空集合不调用服务")
    void consumeDelayQueue() {
        when(redisManager.popExpiredOrderCloseMessages(anyLong()))
                .thenReturn(new HashSet<>(Arrays.asList("N1", "N2")));
        task.consumeDelayQueue();
        verify(orderService).closeOrder("N1");
        verify(orderService).closeOrder("N2");

        when(redisManager.popExpiredOrderCloseMessages(anyLong())).thenReturn(Collections.emptySet());
        task.consumeDelayQueue();
        verify(orderService, never()).closeOrder("N3");
    }

    @Test
    @DisplayName("延迟队列消费：Redis 不可用时不抛异常，单条关单失败不影响后续")
    void consumeDelayQueueHandlesFailures() {
        doThrow(new RedisConnectionFailureException("down"))
                .when(redisManager).popExpiredOrderCloseMessages(anyLong());
        assertDoesNotThrow(() -> task.consumeDelayQueue());
        assertDoesNotThrow(() -> task.consumeDelayQueue());

        doReturn(new HashSet<>(Arrays.asList("N1", "N2")))
                .when(redisManager).popExpiredOrderCloseMessages(anyLong());
        doThrow(new RuntimeException("close failed")).when(orderService).closeOrder("N1");
        assertDoesNotThrow(() -> task.consumeDelayQueue());
        verify(orderService).closeOrder("N2");
    }

    @Test
    @DisplayName("数据库兜底扫描：按 15 分钟查询超时未支付订单并关单")
    void compensate() {
        when(orderService.listTimeoutUnpaid(15)).thenReturn(Arrays.asList(order("N1"), order("N2")));
        task.compensate();
        verify(orderService).listTimeoutUnpaid(15);
        verify(orderService).closeOrder("N1");
        verify(orderService).closeOrder("N2");

        doThrow(new RedisConnectionFailureException("db down")).when(orderService).listTimeoutUnpaid(anyInt());
        assertDoesNotThrow(() -> task.compensate());

        doReturn(Collections.singletonList(order("N3"))).when(orderService).listTimeoutUnpaid(15);
        doThrow(new RuntimeException("close failed")).when(orderService).closeOrder("N3");
        assertDoesNotThrow(() -> task.compensate());
    }

    @Test
    @DisplayName("延迟消息生产者：发送与取消均委托 Redis ZSet 延迟队列")
    void mqProducer() {
        MqProducer producer = new MqProducer(redisManager);
        producer.sendOrderCloseDelay("N20261230001");
        verify(redisManager).sendOrderCloseDelay(eq("N20261230001"), anyLong());
        producer.cancelOrderCloseDelay("N20261230001");
        verify(redisManager).removeOrderCloseDelay("N20261230001");
    }
}
