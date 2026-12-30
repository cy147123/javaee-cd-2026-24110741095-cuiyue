package com.nfmall;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nfmall.common.constant.OrderStatus;
import com.nfmall.common.constant.ResultCode;
import com.nfmall.common.exception.BizException;
import com.nfmall.entity.Item;
import com.nfmall.entity.NfOrder;
import com.nfmall.entity.OrderItem;
import com.nfmall.manager.MqProducer;
import com.nfmall.manager.RedisManager;
import com.nfmall.mapper.ItemMapper;
import com.nfmall.mapper.OrderItemMapper;
import com.nfmall.mapper.OrderMapper;
import com.nfmall.model.dto.OrderCreateDTO;
import com.nfmall.model.dto.OrderItemDTO;
import com.nfmall.model.dto.ShipDTO;
import com.nfmall.model.query.OrderQuery;
import com.nfmall.model.vo.OrderVO;
import com.nfmall.service.DeliveryService;
import com.nfmall.service.impl.OrderServiceImpl;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 订单服务单元测试：下单（优惠码/预扣库存重建/失败回滚）、支付/取消/关单、发货、详情与分页
 */
class OrderServiceImplTest {

    private OrderMapper orderMapper;
    private OrderItemMapper orderItemMapper;
    private ItemMapper itemMapper;
    private RedisManager redisManager;
    private MqProducer mqProducer;
    private DeliveryService deliveryService;
    private TransactionTemplate transactionTemplate;
    private OrderServiceImpl service;

    private final AtomicReference<NfOrder> insertedOrder = new AtomicReference<>();
    private final List<OrderItem> insertedItems = new ArrayList<>();

    @BeforeEach
    void setUp() {
        // 初始化 MyBatis-Plus Lambda 缓存（脱离 Spring 容器时 LambdaQueryWrapper 需要表信息）
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, NfOrder.class);
        TableInfoHelper.initTableInfo(assistant, OrderItem.class);

        orderMapper = mock(OrderMapper.class);
        orderItemMapper = mock(OrderItemMapper.class);
        itemMapper = mock(ItemMapper.class);
        redisManager = mock(RedisManager.class);
        mqProducer = mock(MqProducer.class);
        deliveryService = mock(DeliveryService.class);
        transactionTemplate = mock(TransactionTemplate.class);
        doAnswer(invocation -> {
            Consumer<TransactionStatus> action = invocation.getArgument(0);
            action.accept(null);
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());

        service = new OrderServiceImpl(orderMapper, orderItemMapper, itemMapper,
                redisManager, mqProducer, deliveryService, transactionTemplate);

        insertedOrder.set(null);
        insertedItems.clear();
        doAnswer(invocation -> {
            NfOrder order = invocation.getArgument(0);
            order.setId(100L);
            insertedOrder.set(order);
            return 1;
        }).when(orderMapper).insert(any(NfOrder.class));
        when(orderMapper.selectOne(any())).thenAnswer(invocation -> insertedOrder.get());
        when(orderItemMapper.selectList(any())).thenAnswer(invocation -> new ArrayList<>(insertedItems));
        doAnswer(invocation -> {
            insertedItems.add(invocation.getArgument(0));
            return 1;
        }).when(orderItemMapper).insert(any(OrderItem.class));
        when(deliveryService.getByOrderId(anyLong())).thenReturn(null);
    }

    private Item item(Long id, String price, int stock, Integer status) {
        Item item = new Item();
        item.setId(id);
        item.setCategoryId(1L);
        item.setName("蔚县剪纸·窗花套装");
        item.setPrice(new BigDecimal(price));
        item.setStock(stock);
        item.setSales(12);
        item.setCoverImage("/upload/cover/jianzhi.jpg");
        item.setStatus(status);
        return item;
    }

    private OrderCreateDTO createDto(String couponCode, Long... itemIds) {
        OrderCreateDTO dto = new OrderCreateDTO();
        List<OrderItemDTO> items = new ArrayList<>();
        for (Long id : itemIds) {
            OrderItemDTO it = new OrderItemDTO();
            it.setItemId(id);
            it.setQuantity(1);
            items.add(it);
        }
        dto.setItems(items);
        dto.setReceiver("张三");
        dto.setPhone("13800000001");
        dto.setAddress("江苏省苏州市姑苏区平江路 12 号");
        dto.setCouponCode(couponCode);
        return dto;
    }

    private NfOrder order(Long id, String orderNo, Long userId, Integer status) {
        NfOrder order = new NfOrder();
        order.setId(id);
        order.setOrderNo(orderNo);
        order.setUserId(userId);
        order.setTotalAmount(new BigDecimal("68.00"));
        order.setStatus(status);
        order.setReceiver("张三");
        order.setPhone("13800000001");
        order.setAddress("江苏省苏州市姑苏区平江路 12 号");
        return order;
    }

    private void stubCreateSuccess(Item item) {
        when(itemMapper.selectBatchIds(anyList())).thenReturn(Collections.singletonList(item));
        when(redisManager.deductStock(item.getId(), 1)).thenReturn(true);
        when(itemMapper.deductStock(item.getId(), 1)).thenReturn(1);
        when(itemMapper.increaseSales(item.getId(), 1)).thenReturn(1);
    }

    @Test
    @DisplayName("下单：使用 SHIYI50 立减 50 元，保存订单与明细并发送延迟关单消息")
    void createOrderAppliesCouponAndSavesOrder() {
        Item item = item(1L, "68.00", 200, 1);
        stubCreateSuccess(item);

        OrderVO vo = service.createOrder(2L, createDto("SHIYI50", 1L));

        ArgumentCaptor<NfOrder> orderCaptor = ArgumentCaptor.forClass(NfOrder.class);
        verify(orderMapper).insert(orderCaptor.capture());
        NfOrder saved = orderCaptor.getValue();
        assertEquals(2L, saved.getUserId());
        assertEquals(0, new BigDecimal("18.00").compareTo(saved.getTotalAmount()));
        assertEquals(OrderStatus.UNPAID.getCode(), saved.getStatus());
        assertEquals("张三", saved.getReceiver());

        ArgumentCaptor<OrderItem> itemCaptor = ArgumentCaptor.forClass(OrderItem.class);
        verify(orderItemMapper).insert(itemCaptor.capture());
        assertEquals(100L, itemCaptor.getValue().getOrderId());
        assertEquals(1L, itemCaptor.getValue().getItemId());
        assertEquals("蔚县剪纸·窗花套装", itemCaptor.getValue().getItemName());
        assertEquals(1, itemCaptor.getValue().getQuantity());

        verify(redisManager).evictItemDetail(1L);
        verify(mqProducer).sendOrderCloseDelay(saved.getOrderNo());
        assertEquals(0, new BigDecimal("18.00").compareTo(vo.getTotalAmount()));
        assertEquals("待支付", vo.getStatusDesc());
        assertEquals(1, vo.getOrderItems().size());
        assertNotNull(saved.getOrderNo());
        assertTrue(saved.getOrderNo().length() >= 18);
    }

    @Test
    @DisplayName("下单：优惠码小写带空格同样生效，订单不足 50 元时优惠后为 0 元")
    void createOrderCouponCapsAtOrderAmount() {
        Item item = item(1L, "30.00", 5, 1);
        stubCreateSuccess(item);

        OrderVO vo = service.createOrder(2L, createDto("  shiyi50  ", 1L));

        assertEquals(0, BigDecimal.ZERO.compareTo(vo.getTotalAmount()));
    }

    @Test
    @DisplayName("下单：无效优惠码不抵扣，按原价计算；合并相同作品数量")
    void createOrderInvalidCouponNoDiscountAndMergesQuantity() {
        Item item = item(1L, "68.00", 200, 1);
        when(itemMapper.selectBatchIds(anyList())).thenReturn(Collections.singletonList(item));
        when(redisManager.deductStock(1L, 2)).thenReturn(true);
        when(itemMapper.deductStock(1L, 2)).thenReturn(1);
        when(itemMapper.increaseSales(1L, 2)).thenReturn(1);

        OrderCreateDTO dto = createDto("OTHER", 1L);
        OrderItemDTO extra = new OrderItemDTO();
        extra.setItemId(1L);
        extra.setQuantity(1);
        dto.setItems(new ArrayList<>(Arrays.asList(dto.getItems().get(0), extra)));

        OrderVO vo = service.createOrder(2L, dto);

        assertEquals(0, new BigDecimal("136.00").compareTo(vo.getTotalAmount()));
        verify(redisManager).deductStock(1L, 2);
        verify(itemMapper).deductStock(1L, 2);
    }

    @Test
    @DisplayName("下单：作品不存在抛出 2001，不预扣库存")
    void createOrderItemMissingRejected() {
        when(itemMapper.selectBatchIds(anyList())).thenReturn(Collections.singletonList(item(1L, "68.00", 10, 1)));

        BizException e = assertThrows(BizException.class,
                () -> service.createOrder(2L, createDto(null, 1L, 2L)));

        assertEquals(ResultCode.ITEM_NOT_FOUND.getCode(), e.getCode());
        verify(redisManager, never()).deductStock(anyLong(), anyInt());
        verify(orderMapper, never()).insert(any(NfOrder.class));
    }

    @Test
    @DisplayName("下单：作品已下架抛出 2002 并给出作品名")
    void createOrderOffShelfItemRejected() {
        when(itemMapper.selectBatchIds(anyList())).thenReturn(Collections.singletonList(item(1L, "68.00", 10, 0)));

        BizException e = assertThrows(BizException.class, () -> service.createOrder(2L, createDto(null, 1L)));

        assertEquals(ResultCode.ITEM_OFF_SHELF.getCode(), e.getCode());
        assertTrue(e.getMessage().contains("蔚县剪纸·窗花套装"));
        verify(redisManager, never()).deductStock(anyLong(), anyInt());
    }

    @Test
    @DisplayName("下单：Redis 库存键缺失时按数据库库存重建并重试成功（BUG-11）")
    void createOrderRebuildsRedisStockWhenMissing() {
        Item item = item(1L, "68.00", 200, 1);
        when(itemMapper.selectBatchIds(anyList())).thenReturn(Collections.singletonList(item));
        when(redisManager.deductStock(1L, 1)).thenReturn(false, true);
        when(itemMapper.deductStock(1L, 1)).thenReturn(1);
        when(itemMapper.increaseSales(1L, 1)).thenReturn(1);

        OrderVO vo = service.createOrder(2L, createDto(null, 1L));

        verify(redisManager).initStock(1L, 200);
        verify(redisManager, times(2)).deductStock(1L, 1);
        assertEquals(0, new BigDecimal("68.00").compareTo(vo.getTotalAmount()));
    }

    @Test
    @DisplayName("下单：重建后库存仍不足抛出 2003，不落库不发消息")
    void createOrderStockInsufficientRejected() {
        Item item = item(1L, "68.00", 0, 1);
        when(itemMapper.selectBatchIds(anyList())).thenReturn(Collections.singletonList(item));
        when(redisManager.deductStock(1L, 1)).thenReturn(false, false);

        BizException e = assertThrows(BizException.class, () -> service.createOrder(2L, createDto(null, 1L)));

        assertEquals(ResultCode.STOCK_NOT_ENOUGH.getCode(), e.getCode());
        assertTrue(e.getMessage().contains("库存不足"));
        verify(redisManager).initStock(1L, 0);
        verify(orderMapper, never()).insert(any(NfOrder.class));
        verify(mqProducer, never()).sendOrderCloseDelay(any());
    }

    @Test
    @DisplayName("下单：数据库条件扣减失败回滚 Redis 预扣库存并清理详情缓存")
    void createOrderDbStockFailureRollsBackRedis() {
        Item item = item(1L, "68.00", 1, 1);
        stubCreateSuccess(item);
        when(itemMapper.deductStock(1L, 1)).thenReturn(0);

        BizException e = assertThrows(BizException.class, () -> service.createOrder(2L, createDto(null, 1L)));

        assertEquals(ResultCode.STOCK_NOT_ENOUGH.getCode(), e.getCode());
        verify(redisManager).restoreStock(1L, 1);
        verify(redisManager).evictItemDetail(1L);
        verify(orderMapper, never()).insert(any(NfOrder.class));
        verify(mqProducer, never()).sendOrderCloseDelay(any());
    }

    @Test
    @DisplayName("下单：落库出现非业务异常时回滚 Redis 库存并抛出统一提示")
    void createOrderUnexpectedFailureRollsBackRedis() {
        Item item = item(1L, "68.00", 10, 1);
        stubCreateSuccess(item);
        doThrow(new RuntimeException("db down")).when(itemMapper).deductStock(1L, 1);

        BizException e = assertThrows(BizException.class, () -> service.createOrder(2L, createDto(null, 1L)));

        assertEquals(ResultCode.FAIL.getCode(), e.getCode());
        assertTrue(e.getMessage().contains("下单失败"));
        verify(redisManager).restoreStock(1L, 1);
        verify(redisManager).evictItemDetail(1L);
        verify(mqProducer, never()).sendOrderCloseDelay(any());
    }

    @Test
    @DisplayName("支付：待支付订单改为已支付、记录支付时间、取消延迟关单并释放锁")
    void paySuccessUpdatesStatusAndCancelsDelay() {
        NfOrder order = order(1L, "N1", 2L, OrderStatus.UNPAID.getCode());
        when(orderMapper.selectOne(any())).thenReturn(order);
        when(redisManager.tryLock("order:pay:N1", 10)).thenReturn("token");

        service.pay("N1", 2L);

        assertEquals(OrderStatus.PAID.getCode(), order.getStatus());
        assertNotNull(order.getPayTime());
        verify(orderMapper).updateById(order);
        verify(mqProducer).cancelOrderCloseDelay("N1");
        verify(redisManager).unlock("order:pay:N1", "token");
    }

    @Test
    @DisplayName("支付：锁占用抛出处理中提示；非待支付状态抛出 3002 并释放锁")
    void payRejectsBusyAndInvalidStatus() {
        when(redisManager.tryLock("order:pay:N1", 10)).thenReturn(null);
        BizException busy = assertThrows(BizException.class, () -> service.pay("N1", 2L));
        assertTrue(busy.getMessage().contains("订单正在处理中"));
        verify(orderMapper, never()).selectOne(any());

        NfOrder paid = order(1L, "N1", 2L, OrderStatus.PAID.getCode());
        when(orderMapper.selectOne(any())).thenReturn(paid);
        when(redisManager.tryLock("order:pay:N1", 10)).thenReturn("token");
        BizException statusErr = assertThrows(BizException.class, () -> service.pay("N1", 2L));
        assertEquals(ResultCode.ORDER_STATUS_ERROR.getCode(), statusErr.getCode());
        verify(redisManager).unlock("order:pay:N1", "token");
    }

    @Test
    @DisplayName("支付：订单不存在抛出 3001；非本人订单抛出 403，均释放锁")
    void payRejectsMissingAndNonOwner() {
        when(redisManager.tryLock("order:pay:N404", 10)).thenReturn("t1");
        when(orderMapper.selectOne(any())).thenReturn(null);
        BizException missing = assertThrows(BizException.class, () -> service.pay("N404", 2L));
        assertEquals(ResultCode.ORDER_NOT_FOUND.getCode(), missing.getCode());
        verify(redisManager).unlock("order:pay:N404", "t1");

        NfOrder order = order(1L, "N1", 9L, OrderStatus.UNPAID.getCode());
        when(orderMapper.selectOne(any())).thenReturn(order);
        when(redisManager.tryLock("order:pay:N1", 10)).thenReturn("t2");
        BizException forbidden = assertThrows(BizException.class, () -> service.pay("N1", 2L));
        assertEquals(ResultCode.FORBIDDEN.getCode(), forbidden.getCode());
        verify(redisManager).unlock("order:pay:N1", "t2");
    }

    @Test
    @DisplayName("取消：更新为已取消、回补数据库与 Redis 库存、清理缓存并取消延迟消息")
    void cancelRestoresStockAndRedis() {
        NfOrder order = order(5L, "N5", 2L, OrderStatus.UNPAID.getCode());
        when(orderMapper.selectOne(any())).thenReturn(order);
        when(redisManager.tryLock("order:close:N5", 10)).thenReturn("lock");
        OrderItem oi = new OrderItem();
        oi.setOrderId(5L);
        oi.setItemId(1L);
        oi.setQuantity(2);
        when(orderItemMapper.selectList(any())).thenReturn(Collections.singletonList(oi));

        service.cancel("N5", 2L);

        assertEquals(OrderStatus.CANCELED.getCode(), order.getStatus());
        verify(orderMapper).updateById(order);
        verify(itemMapper).restoreStock(1L, 2);
        verify(redisManager).restoreStock(1L, 2);
        verify(redisManager).evictItemDetail(1L);
        verify(mqProducer).cancelOrderCloseDelay("N5");
        verify(redisManager).unlock("order:close:N5", "lock");
    }

    @Test
    @DisplayName("取消：锁占用、状态非法、非本人均拒绝并释放已获得的锁")
    void cancelRejectsBusyInvalidStatusAndNonOwner() {
        when(redisManager.tryLock("order:close:N5", 10)).thenReturn(null);
        BizException busy = assertThrows(BizException.class, () -> service.cancel("N5", 2L));
        assertTrue(busy.getMessage().contains("订单正在处理中"));

        NfOrder canceled = order(5L, "N5", 2L, OrderStatus.CANCELED.getCode());
        when(orderMapper.selectOne(any())).thenReturn(canceled);
        when(redisManager.tryLock("order:close:N5", 10)).thenReturn("lock");
        BizException statusErr = assertThrows(BizException.class, () -> service.cancel("N5", 2L));
        assertEquals(ResultCode.ORDER_STATUS_ERROR.getCode(), statusErr.getCode());
        verify(redisManager).unlock("order:close:N5", "lock");

        NfOrder other = order(6L, "N6", 9L, OrderStatus.UNPAID.getCode());
        when(orderMapper.selectOne(any())).thenReturn(other);
        when(redisManager.tryLock("order:close:N6", 10)).thenReturn("lock6");
        BizException forbidden = assertThrows(BizException.class, () -> service.cancel("N6", 2L));
        assertEquals(ResultCode.FORBIDDEN.getCode(), forbidden.getCode());
        verify(redisManager).unlock("order:close:N6", "lock6");
    }

    @Test
    @DisplayName("超时关单：未支付订单自动取消并回补库存；锁占用或已处理订单跳过")
    void closeOrderTimeoutAndSkips() {
        when(redisManager.tryLock("order:close:N1", 10)).thenReturn(null);
        service.closeOrder("N1");
        verify(orderMapper, never()).selectOne(any());

        NfOrder paid = order(1L, "N2", 2L, OrderStatus.PAID.getCode());
        when(orderMapper.selectOne(any())).thenReturn(paid);
        when(redisManager.tryLock("order:close:N2", 10)).thenReturn("t2");
        service.closeOrder("N2");
        verify(orderMapper, never()).updateById(any(NfOrder.class));
        verify(redisManager).unlock("order:close:N2", "t2");

        NfOrder unpaid = order(2L, "N3", 2L, OrderStatus.UNPAID.getCode());
        when(orderMapper.selectOne(any())).thenReturn(unpaid);
        when(redisManager.tryLock("order:close:N3", 10)).thenReturn("t3");
        OrderItem oi = new OrderItem();
        oi.setOrderId(2L);
        oi.setItemId(1L);
        oi.setQuantity(1);
        when(orderItemMapper.selectList(any())).thenReturn(Collections.singletonList(oi));

        service.closeOrder("N3");

        assertEquals(OrderStatus.CANCELED.getCode(), unpaid.getStatus());
        verify(itemMapper).restoreStock(1L, 1);
        verify(redisManager).restoreStock(1L, 1);
        verify(mqProducer).cancelOrderCloseDelay("N3");
        verify(redisManager).unlock("order:close:N3", "t3");

        when(orderMapper.selectOne(any())).thenReturn(null);
        when(redisManager.tryLock("order:close:N4", 10)).thenReturn("t4");
        service.closeOrder("N4");
        verify(redisManager).unlock("order:close:N4", "t4");
    }

    @Test
    @DisplayName("发货：已支付订单改为已发货并创建物流记录（携带 DTO 与默认重载）")
    void shipSuccessWithDtoAndDefaultOverload() {
        NfOrder order = order(7L, "N7", 2L, OrderStatus.PAID.getCode());
        when(orderMapper.selectById(7L)).thenReturn(order);
        ShipDTO dto = new ShipDTO();
        dto.setCarrier("顺丰速运");
        dto.setTrackingNo("SF202612300001");

        service.ship(7L, dto);

        assertEquals(OrderStatus.SHIPPED.getCode(), order.getStatus());
        verify(orderMapper).updateById(order);
        verify(deliveryService).create(7L, "N7", "顺丰速运", "SF202612300001");

        NfOrder order2 = order(8L, "N8", 2L, OrderStatus.PAID.getCode());
        when(orderMapper.selectById(8L)).thenReturn(order2);
        service.ship(8L);
        assertEquals(OrderStatus.SHIPPED.getCode(), order2.getStatus());
        verify(deliveryService).create(8L, "N8", null, null);
    }

    @Test
    @DisplayName("发货：订单不存在 3001、非已支付 3002，不创建物流记录")
    void shipRejectsNotFoundAndWrongStatus() {
        when(orderMapper.selectById(404L)).thenReturn(null);
        BizException notFound = assertThrows(BizException.class, () -> service.ship(404L));
        assertEquals(ResultCode.ORDER_NOT_FOUND.getCode(), notFound.getCode());

        when(orderMapper.selectById(9L)).thenReturn(order(9L, "N9", 2L, OrderStatus.UNPAID.getCode()));
        BizException statusErr = assertThrows(BizException.class, () -> service.ship(9L));
        assertEquals(ResultCode.ORDER_STATUS_ERROR.getCode(), statusErr.getCode());
        verify(deliveryService, never()).create(anyLong(), any(), any(), any());
    }

    @Test
    @DisplayName("详情：管理员可查任意订单，非本人用户 403，不存在 3001，未知状态描述为「未知」")
    void detailAccessAndStatusDesc() {
        NfOrder order = order(3L, "N3", 2L, 99);
        when(orderMapper.selectOne(any())).thenReturn(order);

        OrderVO adminView = service.detail("N3", null);
        assertEquals("未知", adminView.getStatusDesc());
        assertEquals(0, new BigDecimal("68.00").compareTo(adminView.getTotalAmount()));

        OrderVO userView = service.detail("N3", 2L);
        assertEquals("N3", userView.getOrderNo());

        BizException forbidden = assertThrows(BizException.class, () -> service.detail("N3", 9L));
        assertEquals(ResultCode.FORBIDDEN.getCode(), forbidden.getCode());

        when(orderMapper.selectOne(any())).thenReturn(null);
        BizException notFound = assertThrows(BizException.class, () -> service.detail("N404", 2L));
        assertEquals(ResultCode.ORDER_NOT_FOUND.getCode(), notFound.getCode());
    }

    @Test
    @DisplayName("分页：前台按当前用户过滤，后台不注入用户条件，超时列表委托 Mapper")
    void pageQueriesUserFilterAndTimeoutList() {
        NfOrder order = order(1L, "N1", 2L, OrderStatus.PAID.getCode());
        when(orderMapper.selectPageByQuery(any(Page.class), any(OrderQuery.class))).thenAnswer(invocation -> {
            Page<NfOrder> page = new Page<>(1, 10);
            page.setRecords(new ArrayList<>(Collections.singletonList(order)));
            page.setTotal(1);
            return page;
        });

        OrderQuery userQuery = new OrderQuery();
        IPage<OrderVO> userPage = service.pageForUser(2L, userQuery);
        assertEquals(2L, userQuery.getUserId());
        assertEquals(1, userPage.getTotal());
        assertEquals("已支付", userPage.getRecords().get(0).getStatusDesc());

        OrderQuery adminQuery = new OrderQuery();
        service.pageForAdmin(adminQuery);
        assertEquals(null, adminQuery.getUserId());

        when(orderMapper.selectTimeoutUnpaid(15)).thenReturn(Collections.singletonList(order));
        List<NfOrder> timeout = service.listTimeoutUnpaid(15);
        assertEquals(1, timeout.size());
        verify(orderMapper, times(2)).selectPageByQuery(any(Page.class), any(OrderQuery.class));
    }
}
