package com.nfmall;

import com.nfmall.entity.DeliveryInfo;
import com.nfmall.mapper.DeliveryInfoMapper;
import com.nfmall.model.vo.DeliveryVO;
import com.nfmall.service.impl.DeliveryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 物流服务单元测试：空参数、状态文案、默认快递与自动运单号、幂等重复创建
 */
class DeliveryServiceImplTest {

    private DeliveryInfoMapper deliveryInfoMapper;
    private DeliveryServiceImpl service;

    @BeforeEach
    void setUp() {
        deliveryInfoMapper = mock(DeliveryInfoMapper.class);
        service = new DeliveryServiceImpl(deliveryInfoMapper);
    }

    private DeliveryInfo info(Integer status) {
        DeliveryInfo info = new DeliveryInfo();
        info.setId(1L);
        info.setOrderId(9L);
        info.setOrderNo("N20261230001");
        info.setCarrier("顺丰速运");
        info.setTrackingNo("SF20261230001");
        info.setStatus(status);
        return info;
    }

    @Test
    @DisplayName("按订单 ID / 订单号查询：空参数返回 null，状态文案正确")
    void queriesAndStatusDesc() {
        assertNull(service.getByOrderId(null));
        assertNull(service.getByOrderNo(null));
        assertNull(service.getByOrderNo("   "));

        when(deliveryInfoMapper.selectOne(any())).thenReturn(null);
        assertNull(service.getByOrderId(9L));

        when(deliveryInfoMapper.selectOne(any())).thenReturn(info(2));
        DeliveryVO signed = service.getByOrderId(9L);
        assertNotNull(signed);
        assertEquals("已签收", signed.getStatusDesc());
        assertEquals("SF20261230001", signed.getTrackingNo());

        when(deliveryInfoMapper.selectOne(any())).thenReturn(info(1));
        DeliveryVO shipped = service.getByOrderNo("N20261230001");
        assertEquals("已发货", shipped.getStatusDesc());
    }

    @Test
    @DisplayName("创建物流：已存在返回原记录，不重复插入")
    void createReturnsExisting() {
        when(deliveryInfoMapper.selectOne(any())).thenReturn(info(1));
        DeliveryVO existing = service.create(9L, "N20261230001", null, null);
        assertEquals("SF20261230001", existing.getTrackingNo());
        verify(deliveryInfoMapper, never()).insert(any(DeliveryInfo.class));
    }

    @Test
    @DisplayName("创建物流：默认顺丰速运并自动生成运单号")
    void createDefaults() {
        when(deliveryInfoMapper.selectOne(any())).thenReturn(null);
        doAnswer(invocation -> {
            DeliveryInfo arg = invocation.getArgument(0);
            arg.setId(2L);
            return 1;
        }).when(deliveryInfoMapper).insert(any(DeliveryInfo.class));

        DeliveryVO vo = service.create(9L, "N20261230001", null, " ");
        assertEquals(2L, vo.getId());
        assertEquals("顺丰速运", vo.getCarrier());
        assertTrue(vo.getTrackingNo().startsWith("NFN20261230001"));
        assertEquals(1, vo.getStatus());
        assertEquals("已发货", vo.getStatusDesc());
        assertNotNull(vo.getShipTime());
    }

    @Test
    @DisplayName("创建物流：指定快递公司与运单号时保留自定义值并去除空格")
    void createCustom() {
        when(deliveryInfoMapper.selectOne(any())).thenReturn(null);
        DeliveryVO vo = service.create(9L, "N20261230001", " 中通快递 ", " ZT888 ");
        assertEquals("中通快递", vo.getCarrier());
        assertEquals("ZT888", vo.getTrackingNo());
    }
}
