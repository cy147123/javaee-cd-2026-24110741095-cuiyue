package com.nfmall.model.query;

import lombok.Data;

import javax.validation.constraints.Min;

/**
 * 订单查询条件
 */
@Data
public class OrderQuery {

    /** 按用户过滤 */
    private Long userId;

    /** 按状态过滤 */
    private Integer status;

    /** 订单号模糊 */
    private String orderNo;

    @Min(value = 1, message = "页码至少为1")
    private long page = 1;

    @Min(value = 1, message = "每页条数至少为1")
    private long size = 10;
}
