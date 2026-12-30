package com.nfmall.model.dto;

import javax.validation.Valid;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotEmpty;
import javax.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/**
 * 下单请求参数
 */
@Data
public class OrderCreateDTO {

    /** 购买的作品列表 */
    @NotEmpty(message = "购买清单不能为空")
    @Valid
    private List<OrderItemDTO> items;

    @NotBlank(message = "收货人不能为空")
    private String receiver;

    @NotBlank(message = "联系电话不能为空")
    private String phone;

    @NotBlank(message = "收货地址不能为空")
    private String address;

    /** 优惠码（可选，目前支持 SHIYI50：立减 50 元，不足 50 元按实付 0 元计） */
    @Size(max = 32, message = "优惠码长度不能超过32位")
    private String couponCode;
}
