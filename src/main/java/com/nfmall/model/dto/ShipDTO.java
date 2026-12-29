package com.nfmall.model.dto;

import lombok.Data;

import javax.validation.constraints.NotBlank;

/**
 * 后台发货请求参数（可不传，默认顺丰速运并自动生成运单号）
 */
@Data
public class ShipDTO {

    @NotBlank(message = "快递公司不能为空")
    private String carrier;

    @NotBlank(message = "运单号不能为空")
    private String trackingNo;
}
