package com.nfmall;

import com.nfmall.common.exception.BizException;
import com.nfmall.common.utils.RedisUtil;
import com.nfmall.entity.Item;
import com.nfmall.mapper.ItemMapper;
import com.nfmall.model.vo.CartItemVO;
import com.nfmall.service.impl.CartServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 购物车服务单元测试（RedisUtil 与 ItemMapper 全部 Mock）：使用 cart:user:{userId} Hash
 */
class CartServiceImplTest {

    private RedisUtil redisUtil;
    private ItemMapper itemMapper;
    private CartServiceImpl service;

    @BeforeEach
    void setUp() {
        redisUtil = mock(RedisUtil.class);
        itemMapper = mock(ItemMapper.class);
        service = new CartServiceImpl(redisUtil, itemMapper);
    }

    private Item item(Long id, int stock, int status) {
        Item item = new Item();
        item.setId(id);
        item.setName("景德镇青花瓷杯");
        item.setCoverImage("/upload/cover/qinghua.jpg");
        item.setPrice(new BigDecimal("158.00"));
        item.setStock(stock);
        item.setStatus(status);
        return item;
    }

    @Test
    @DisplayName("加购：新条目累加数量，超出库存或下架/不存在被拒")
    void addItem() {
        when(itemMapper.selectById(5L)).thenReturn(item(5L, 10, 1));
        when(redisUtil.hGet("cart:user:2", "5")).thenReturn(null);
        service.add(2L, 5L, 2);
        verify(redisUtil).hSet("cart:user:2", "5", "2");

        when(redisUtil.hGet("cart:user:2", "5")).thenReturn("3");
        service.add(2L, 5L, 2);
        verify(redisUtil).hSet("cart:user:2", "5", "5");

        when(redisUtil.hGet("cart:user:2", "5")).thenReturn("9");
        BizException stock = assertThrows(BizException.class, () -> service.add(2L, 5L, 2));
        assertEquals(2003, stock.getCode());

        when(itemMapper.selectById(6L)).thenReturn(item(6L, 10, 0));
        BizException offShelf = assertThrows(BizException.class, () -> service.add(2L, 6L, 1));
        assertEquals(2002, offShelf.getCode());

        when(itemMapper.selectById(7L)).thenReturn(null);
        BizException notFound = assertThrows(BizException.class, () -> service.add(2L, 7L, 1));
        assertEquals(2001, notFound.getCode());
    }

    @Test
    @DisplayName("修改数量：<=0 移除条目，超过库存被拒，正常值写回 Hash")
    void updateQuantity() {
        when(itemMapper.selectById(5L)).thenReturn(item(5L, 10, 1));
        service.updateQuantity(2L, 5L, 0);
        verify(redisUtil).hDelete("cart:user:2", "5");

        BizException stock = assertThrows(BizException.class, () -> service.updateQuantity(2L, 5L, 11));
        assertEquals(2003, stock.getCode());

        service.updateQuantity(2L, 5L, 4);
        verify(redisUtil).hSet("cart:user:2", "5", "4");
    }

    @Test
    @DisplayName("移除、清空与列表：缺失作品跳过，小计金额正确")
    void removeClearAndList() {
        service.remove(2L, 5L);
        verify(redisUtil).hDelete("cart:user:2", "5");

        service.clear(2L);
        verify(redisUtil).delete("cart:user:2");

        Map<Object, Object> entries = new HashMap<>();
        entries.put("5", "2");
        entries.put("99", "1");
        when(redisUtil.hGetAll("cart:user:2")).thenReturn(entries);
        when(itemMapper.selectById(5L)).thenReturn(item(5L, 10, 1));
        when(itemMapper.selectById(99L)).thenReturn(null);

        List<CartItemVO> list = service.list(2L);
        assertEquals(1, list.size());
        CartItemVO vo = list.get(0);
        assertEquals(5L, vo.getItemId());
        assertEquals("景德镇青花瓷杯", vo.getItemName());
        assertEquals(2, vo.getQuantity());
        assertEquals(new BigDecimal("316.00"), vo.getSubtotal());
    }

    @Test
    @DisplayName("空购物车返回空列表")
    void emptyCart() {
        when(redisUtil.hGetAll("cart:user:3")).thenReturn(new HashMap<>());
        assertEquals(0, service.list(3L).size());
        verify(itemMapper, never()).selectById(any());
    }
}
