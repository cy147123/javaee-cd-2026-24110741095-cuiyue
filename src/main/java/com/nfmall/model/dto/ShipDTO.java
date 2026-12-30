package com.nfmall.model.dto;

import lombok.Data;

import javax.validation.constraints.Size;

/**
 * 后台发货请求参数（快递公司与运单号均可不传，默认顺丰速运并自动生成运单号）
 */
@Data
public class ShipDTO {

    @Size(max = 64, message = "快递公司不能超过64个字符")
    private String carrier;

    @Size(max = 64, message = "运单号不能超过64个字符")
    private String trackingNo;
}
