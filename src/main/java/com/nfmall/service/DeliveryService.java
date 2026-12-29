package com.nfmall.service;

import com.nfmall.model.vo.DeliveryVO;

/**
 * 物流信息服务
 */
public interface DeliveryService {

    /** 按订单ID查询物流信息，无记录返回 null */
    DeliveryVO getByOrderId(Long orderId);

    /** 按订单号查询物流信息，无记录返回 null */
    DeliveryVO getByOrderNo(String orderNo);

    /** 发货时创建物流记录（同一订单重复调用直接返回已有记录） */
    DeliveryVO create(Long orderId, String orderNo, String carrier, String trackingNo);
}
