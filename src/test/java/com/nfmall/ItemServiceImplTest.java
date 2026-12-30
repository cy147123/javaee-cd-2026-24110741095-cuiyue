package com.nfmall;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nfmall.common.exception.BizException;
import com.nfmall.entity.Category;
import com.nfmall.entity.Item;
import com.nfmall.manager.RedisManager;
import com.nfmall.mapper.CategoryMapper;
import com.nfmall.mapper.ItemMapper;
import com.nfmall.model.query.ItemQuery;
import com.nfmall.model.vo.ItemDetailVO;
import com.nfmall.model.vo.ItemVO;
import com.nfmall.service.impl.ItemServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 作品服务单元测试：分页转换、详情缓存命中/回源、启动库存同步、新增/修改/上下架/删除与缓存失效
 */
class ItemServiceImplTest {

    private ItemMapper itemMapper;
    private CategoryMapper categoryMapper;
    private RedisManager redisManager;
    private ItemServiceImpl service;

    @BeforeEach
    void setUp() {
        itemMapper = mock(ItemMapper.class);
        categoryMapper = mock(CategoryMapper.class);
        redisManager = mock(RedisManager.class);
        service = new ItemServiceImpl(itemMapper, categoryMapper, redisManager, new ObjectMapper());
    }

    private Item item(Long id) {
        Item item = new Item();
        item.setId(id);
        item.setCategoryId(1L);
        item.setName("蔚县剪纸·窗花套装");
        item.setDescription("手工点彩染色");
        item.setPrice(new BigDecimal("68.00"));
        item.setStock(200);
        item.setSales(12);
        item.setCoverImage("/upload/cover/jianzhi.jpg");
        item.setImages("/upload/detail/1.jpg,/upload/detail/2.jpg");
        item.setStatus(1);
        item.setVersion(3);
        return item;
    }

    @Test
    @DisplayName("前台分页只查上架作品并补充分类名")
    void pageForFront() {
        ItemQuery query = new ItemQuery();
        Page<Item> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(item(1L)));
        page.setTotal(1);
        doReturn(page).when(itemMapper).selectPageByQuery(any(), any());
        Category c = new Category();
        c.setId(1L);
        c.setName("剪纸");
        doReturn(Collections.singletonList(c)).when(categoryMapper).selectList(any());

        IPage<ItemVO> result = service.pageForFront(query);
        assertEquals(1, query.getStatus());
        assertEquals(1, result.getRecords().size());
        assertEquals("剪纸", result.getRecords().get(0).getCategoryName());
    }

    @Test
    @DisplayName("后台分页不加载分类名")
    void pageForAdmin() {
        ItemQuery query = new ItemQuery();
        Page<Item> page = new Page<>(1, 10);
        page.setRecords(Collections.singletonList(item(7L)));
        doReturn(page).when(itemMapper).selectPageByQuery(any(), any());

        IPage<ItemVO> result = service.pageForAdmin(query);
        assertEquals(1, result.getRecords().size());
        assertNull(result.getRecords().get(0).getCategoryName());
        verify(categoryMapper, never()).selectList(any());
    }

    @Test
    @DisplayName("详情命中 Redis 缓存直接反序列化返回")
    void detailCacheHit() throws Exception {
        ItemDetailVO cached = new ItemDetailVO();
        cached.setId(1L);
        cached.setName("缓存中的作品");
        String json = new ObjectMapper().writeValueAsString(cached);
        when(redisManager.get("cache:item:detail:1")).thenReturn(json);

        ItemDetailVO vo = service.detail(1L);
        assertEquals("缓存中的作品", vo.getName());
        verify(itemMapper, never()).selectById(any());
    }

    @Test
    @DisplayName("详情未命中缓存回源数据库，拆分详情图并写入缓存")
    void detailCacheMiss() {
        when(redisManager.get("cache:item:detail:1")).thenReturn(null);
        when(itemMapper.selectById(1L)).thenReturn(item(1L));
        Category c = new Category();
        c.setId(1L);
        c.setName("剪纸");
        when(categoryMapper.selectById(1L)).thenReturn(c);

        ItemDetailVO vo = service.detail(1L);
        assertEquals("蔚县剪纸·窗花套装", vo.getName());
        assertEquals("剪纸", vo.getCategoryName());
        assertEquals(2, vo.getImages().size());
        verify(redisManager).set(eq("cache:item:detail:1"), anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("详情：无详情图返回空列表，分类缺失不报错，作品不存在返回 2001")
    void detailEdgeCases() {
        when(redisManager.get(anyString())).thenReturn(null);
        Item noImages = item(2L);
        noImages.setImages(null);
        noImages.setCategoryId(9L);
        when(itemMapper.selectById(2L)).thenReturn(noImages);
        when(categoryMapper.selectById(9L)).thenReturn(null);

        ItemDetailVO vo = service.detail(2L);
        assertEquals(0, vo.getImages().size());
        assertNull(vo.getCategoryName());

        when(itemMapper.selectById(99999L)).thenReturn(null);
        BizException e = assertThrows(BizException.class, () -> service.detail(99999L));
        assertEquals(2001, e.getCode());
    }

    @Test
    @DisplayName("启动同步：按数据库库存初始化 Redis，异常时仅告警不抛出")
    void syncStockOnStartup() {
        doReturn(Arrays.asList(item(1L), item(2L))).when(itemMapper).selectList(any());
        service.syncStockToRedisOnStartup();
        verify(redisManager).initStock(1L, 200);
        verify(redisManager).initStock(2L, 200);

        doThrow(new RuntimeException("redis down")).when(itemMapper).selectList(any());
        service.syncStockToRedisOnStartup();
    }

    @Test
    @DisplayName("新增作品：默认上架并同步 Redis 库存")
    void createItem() {
        Item item = item(null);
        item.setStatus(null);
        item.setStock(50);
        doAnswer(invocation -> {
            Item arg = invocation.getArgument(0);
            arg.setId(8L);
            return 1;
        }).when(itemMapper).insert(any(Item.class));

        Long id = service.create(item);
        assertEquals(8L, id);
        assertEquals(1, item.getStatus());
        verify(itemMapper).insert(item);
        verify(redisManager).initStock(8L, 50);
    }

    @Test
    @DisplayName("修改作品：缺少 ID 或不存在被拒，成功时刷新库存并清理详情缓存")
    void updateItem() {
        BizException noId = assertThrows(BizException.class, () -> service.update(new Item()));
        assertEquals(400, noId.getCode());

        Item missing = item(99L);
        when(itemMapper.selectById(99L)).thenReturn(null);
        BizException notFound = assertThrows(BizException.class, () -> service.update(missing));
        assertEquals(2001, notFound.getCode());

        Item db = item(1L);
        when(itemMapper.selectById(1L)).thenReturn(db);
        Item update = new Item();
        update.setId(1L);
        update.setStock(150);
        service.update(update);
        assertEquals(3, update.getVersion());
        verify(itemMapper).updateById(update);
        verify(redisManager).initStock(1L, 150);
        verify(redisManager).delete("cache:item:detail:1");
    }

    @Test
    @DisplayName("上下架与删除：非法状态、记录不存在及成功路径")
    void changeStatusAndDelete() {
        BizException invalid = assertThrows(BizException.class, () -> service.changeStatus(1L, 2));
        assertEquals(400, invalid.getCode());
        when(itemMapper.selectById(88L)).thenReturn(null);
        BizException notFound = assertThrows(BizException.class, () -> service.changeStatus(88L, 0));
        assertEquals(2001, notFound.getCode());

        Item db = item(1L);
        when(itemMapper.selectById(1L)).thenReturn(db);
        service.changeStatus(1L, 0);
        assertEquals(0, db.getStatus());
        verify(itemMapper).updateById(db);
        verify(redisManager).delete("cache:item:detail:1");

        when(itemMapper.selectById(77L)).thenReturn(null);
        BizException deleteMissing = assertThrows(BizException.class, () -> service.delete(77L));
        assertEquals(2001, deleteMissing.getCode());

        when(itemMapper.selectById(1L)).thenReturn(db);
        service.delete(1L);
        verify(itemMapper).deleteById(1L);
        verify(redisManager).delete("stock:item:1");
    }
}
