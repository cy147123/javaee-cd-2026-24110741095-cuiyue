package com.nfmall;

import com.nfmall.common.exception.BizException;
import com.nfmall.entity.Category;
import com.nfmall.entity.Item;
import com.nfmall.mapper.CategoryMapper;
import com.nfmall.mapper.ItemMapper;
import com.nfmall.model.vo.CategoryVO;
import com.nfmall.service.impl.CategoryServiceImpl;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 分类服务单元测试：上下架作品计数、排序默认值、删除前校验
 */
class CategoryServiceImplTest {

    private CategoryMapper categoryMapper;
    private ItemMapper itemMapper;
    private CategoryServiceImpl service;

    @BeforeEach
    void setUp() {
        // 初始化 MyBatis-Plus Lambda 缓存（脱离 Spring 容器时 LambdaQueryWrapper 需要表信息）
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(new MybatisConfiguration(), "");
        TableInfoHelper.initTableInfo(assistant, Item.class);
        TableInfoHelper.initTableInfo(assistant, Category.class);
        categoryMapper = mock(CategoryMapper.class);
        itemMapper = mock(ItemMapper.class);
        service = new CategoryServiceImpl(categoryMapper, itemMapper);
    }

    @Test
    @DisplayName("前台分类列表按上架作品计数，无作品分类为 0")
    void listForFrontCountsOnShelfItems() {
        Category c1 = new Category();
        c1.setId(1L);
        c1.setName("剪纸");
        Category c2 = new Category();
        c2.setId(2L);
        c2.setName("刺绣");
        doReturn(Arrays.asList(c1, c2)).when(categoryMapper).selectList(any());
        Item item = new Item();
        item.setId(5L);
        item.setCategoryId(1L);
        doReturn(Collections.singletonList(item)).when(itemMapper).selectList(any());

        List<CategoryVO> list = service.listForFront();
        assertEquals(2, list.size());
        assertEquals(1L, list.get(0).getItemCount());
        assertEquals(0L, list.get(1).getItemCount());
        assertEquals("剪纸", list.get(0).getName());
    }

    @Test
    @DisplayName("后台分类列表统计全部作品")
    void listForAdminCountsAllItems() {
        Category c1 = new Category();
        c1.setId(1L);
        c1.setName("剪纸");
        doReturn(Collections.singletonList(c1)).when(categoryMapper).selectList(any());
        Item i1 = new Item();
        i1.setId(5L);
        i1.setCategoryId(1L);
        Item i2 = new Item();
        i2.setId(6L);
        i2.setCategoryId(1L);
        doReturn(Arrays.asList(i1, i2)).when(itemMapper).selectList(any());

        List<CategoryVO> list = service.listForAdmin();
        assertEquals(1, list.size());
        assertEquals(2L, list.get(0).getItemCount());
    }

    @Test
    @DisplayName("新增分类 sort 为空时默认 0")
    void createDefaultsSort() {
        Category c = new Category();
        c.setName("新分类");
        doAnswer(invocation -> {
            Category arg = invocation.getArgument(0);
            arg.setId(10L);
            return 1;
        }).when(categoryMapper).insert(any(Category.class));

        Long id = service.create(c);
        assertEquals(10L, id);
        assertEquals(0, c.getSort());
        verify(categoryMapper).insert(c);
    }

    @Test
    @DisplayName("修改分类缺少 ID 抛出 400，删除有作品的分类被拒绝")
    void updateAndDeleteValidation() {
        BizException noId = assertThrows(BizException.class, () -> service.update(new Category()));
        assertEquals(400, noId.getCode());

        Category c = new Category();
        c.setId(1L);
        service.update(c);
        verify(categoryMapper).updateById(c);

        when(itemMapper.selectCount(any())).thenReturn(2L);
        BizException blocked = assertThrows(BizException.class, () -> service.delete(1L));
        assertEquals(500, blocked.getCode());

        when(itemMapper.selectCount(any())).thenReturn(0L);
        service.delete(1L);
        verify(categoryMapper).deleteById(1L);
    }
}
