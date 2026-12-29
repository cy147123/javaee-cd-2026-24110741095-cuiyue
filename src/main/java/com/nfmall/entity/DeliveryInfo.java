package com.nfmall.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 物流信息实体
 */
@Data
@TableName("delivery_info")
public class DeliveryInfo {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    private String orderNo;

    /** 快递公司 */
    private String carrier;

    /** 运单号 */
    private String trackingNo;

    /** 1已发货 2已签收 */
    private Integer status;

    private LocalDateTime shipTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;
}
