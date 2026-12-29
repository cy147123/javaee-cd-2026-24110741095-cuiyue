package com.nfmall.model.vo;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 物流信息视图
 */
@Data
public class DeliveryVO {

    private Long id;

    private Long orderId;

    private String orderNo;

    private String carrier;

    private String trackingNo;

    /** 1已发货 2已签收 */
    private Integer status;

    private String statusDesc;

    private LocalDateTime shipTime;
}
