package com.nfmall;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.nfmall.common.exception.BizException;
import com.nfmall.common.utils.UserContext;
import com.nfmall.controller.admin.AdminItemController;
import com.nfmall.controller.admin.AdminOrderController;
import com.nfmall.controller.admin.AdminUserController;
import com.nfmall.controller.front.CartController;
import com.nfmall.controller.front.CategoryController;
import com.nfmall.controller.front.ItemController;
import com.nfmall.controller.front.OrderController;
import com.nfmall.controller.front.PayController;
import com.nfmall.manager.OssManager;
import com.nfmall.model.dto.CartAddDTO;
import com.nfmall.model.dto.ItemSaveDTO;
import com.nfmall.model.dto.OrderCreateDTO;
import com.nfmall.model.dto.ShipDTO;
import com.nfmall.model.query.ItemQuery;
import com.nfmall.model.query.OrderQuery;
import com.nfmall.model.vo.CategoryVO;
import com.nfmall.model.vo.CartItemVO;
import com.nfmall.model.vo.DeliveryVO;
import com.nfmall.model.vo.ItemDetailVO;
import com.nfmall.model.vo.LoginVO;
import com.nfmall.model.vo.OrderVO;
import com.nfmall.model.vo.UserVO;
import com.nfmall.service.CartService;
import com.nfmall.service.CategoryService;
import com.nfmall.service.ItemService;
import com.nfmall.service.OrderService;
import com.nfmall.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 控制器层单元测试：直接调用控制器方法，Service 全部 Mock，验证参数透传与统一 Result 包装
 */
class ControllerUnitTest {

    private ItemService itemService;
    private CategoryService categoryService;
    private CartService cartService;
    private OrderService orderService;
    private UserService userService;
    private OssManager ossManager;

    @BeforeEach
    void setUp() {
        itemService = mock(ItemService.class);
        categoryService = mock(CategoryService.class);
        cartService = mock(CartService.class);
        orderService = mock(OrderService.class);
        userService = mock(UserService.class);
        ossManager = mock(OssManager.class);
        UserContext.set(2L, "zhangsan", "USER");
    }

    @AfterEach
    void tearDown() {
        UserContext.clear();
    }

    @Test
    @DisplayName("前台作品/分类接口返回统一 Result")
    void frontItemAndCategory() {
        ItemController itemController = new ItemController(itemService);
        ItemQuery query = new ItemQuery();
        IPage<com.nfmall.model.vo.ItemVO> page = new Page<>();
        when(itemService.pageForFront(query)).thenReturn(page);
        ItemDetailVO detail = new ItemDetailVO();
        detail.setId(1L);
        when(itemService.detail(1L)).thenReturn(detail);

        assertEquals(200, itemController.list(query).getCode());
        assertSame(page, itemController.list(query).getData());
        assertSame(detail, itemController.detail(1L).getData());

        CategoryController categoryController = new CategoryController(categoryService);
        List<CategoryVO> cats = Collections.singletonList(new CategoryVO());
        when(categoryService.listForFront()).thenReturn(cats);
        assertEquals(200, categoryController.list().getCode());
        assertSame(cats, categoryController.list().getData());
    }

    @Test
    @DisplayName("购物车控制器的增删改查调用 CartService")
    void frontCart() {
        CartController controller = new CartController(cartService);
        List<CartItemVO> list = Collections.singletonList(new CartItemVO());
        when(cartService.list(2L)).thenReturn(list);

        CartAddDTO add = new CartAddDTO();
        add.setItemId(5L);
        add.setQuantity(2);
        assertEquals(200, controller.list().getCode());
        assertSame(list, controller.list().getData());
        assertEquals(200, controller.add(add).getCode());
        assertEquals(200, controller.updateQuantity(5L, 3).getCode());
        assertEquals(200, controller.remove(5L).getCode());
        assertEquals(200, controller.clear().getCode());

        verify(cartService).add(2L, 5L, 2);
        verify(cartService).updateQuantity(2L, 5L, 3);
        verify(cartService).remove(2L, 5L);
        verify(cartService).clear(2L);
    }

    @Test
    @DisplayName("订单控制器：下单/分页/详情/物流/取消")
    void frontOrderAndPay() {
        OrderController controller = new OrderController(orderService);
        OrderCreateDTO dto = new OrderCreateDTO();
        OrderVO vo = new OrderVO();
        vo.setOrderNo("N1");
        DeliveryVO delivery = new DeliveryVO();
        delivery.setTrackingNo("SF1");
        vo.setDelivery(delivery);
        when(orderService.createOrder(eq(2L), any(OrderCreateDTO.class))).thenReturn(vo);
        IPage<OrderVO> page = new Page<>();
        OrderQuery query = new OrderQuery();
        when(orderService.pageForUser(eq(2L), any(OrderQuery.class))).thenReturn(page);
        when(orderService.detail("N1", 2L)).thenReturn(vo);

        assertSame(vo, controller.create(dto).getData());
        assertSame(page, controller.myOrders(query).getData());
        assertSame(vo, controller.detail("N1").getData());
        assertSame(delivery, controller.delivery("N1").getData());
        assertEquals(200, controller.cancel("N1").getCode());

        PayController payController = new PayController(orderService);
        assertEquals(200, payController.pay("N1").getCode());
        verify(orderService).pay("N1", 2L);
        verify(orderService).cancel("N1", 2L);
    }

    @Test
    @DisplayName("后台作品控制器：分页/新增/修改/上下架/删除/上传")
    void adminItem() {
        AdminItemController controller = new AdminItemController(itemService, ossManager);
        ItemQuery query = new ItemQuery();
        IPage<com.nfmall.model.vo.ItemVO> page = new Page<>();
        when(itemService.pageForAdmin(query)).thenReturn(page);
        when(itemService.create(any(com.nfmall.entity.Item.class))).thenReturn(12L);

        ItemSaveDTO dto = new ItemSaveDTO();
        dto.setId(12L);
        dto.setCategoryId(1L);
        dto.setName("测试作品");
        dto.setPrice(new BigDecimal("68.00"));
        dto.setStock(10);
        dto.setStatus(1);

        assertEquals(200, controller.page(query).getCode());
        assertEquals(12L, controller.create(dto).getData());
        assertEquals(200, controller.update(dto).getCode());
        assertEquals(200, controller.changeStatus(12L, 0).getCode());
        assertEquals(200, controller.delete(12L).getCode());

        MultipartFile file = mock(MultipartFile.class);
        when(ossManager.uploadImage(file)).thenReturn("/upload/cover/a.png");
        assertEquals("/upload/cover/a.png", controller.upload(file).getData());

        verify(itemService).update(any(com.nfmall.entity.Item.class));
        verify(itemService).changeStatus(12L, 0);
        verify(itemService).delete(12L);
    }

    @Test
    @DisplayName("后台订单控制器：分页/详情/发货（可空 body）")
    void adminOrder() {
        AdminOrderController controller = new AdminOrderController(orderService);
        OrderQuery query = new OrderQuery();
        IPage<OrderVO> page = new Page<>();
        OrderVO vo = new OrderVO();
        when(orderService.pageForAdmin(query)).thenReturn(page);
        when(orderService.detail("N1", null)).thenReturn(vo);

        assertEquals(200, controller.page(query).getCode());
        assertSame(vo, controller.detail("N1").getData());
        assertEquals(200, controller.ship(9L, null).getCode());
        ShipDTO dto = new ShipDTO();
        dto.setCarrier("顺丰速运");
        dto.setTrackingNo("SF20261230001");
        assertEquals(200, controller.ship(9L, dto).getCode());
        verify(orderService).ship(9L, null);
        verify(orderService).ship(9L, dto);
    }

    @Test
    @DisplayName("后台用户控制器：分页/启停，禁止禁用当前登录管理员")
    void adminUser() {
        AdminUserController controller = new AdminUserController(userService);
        UserContext.set(2L, "admin", "ADMIN");
        IPage<UserVO> page = new Page<>();
        when(userService.page(1L, 10L)).thenReturn(page);

        assertEquals(200, controller.page(1L, 10L).getCode());
        assertEquals(200, controller.changeStatus(3L, 0).getCode());
        assertEquals(200, controller.changeStatus(2L, 1).getCode());

        BizException e = assertThrows(BizException.class, () -> controller.changeStatus(2L, 0));
        assertEquals(400, e.getCode());
        verify(userService).changeStatus(3L, 0);
        verify(userService).changeStatus(2L, 1);
    }
}
