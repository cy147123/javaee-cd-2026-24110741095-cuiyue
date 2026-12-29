package com.nfmall.model.query;

import lombok.Data;

import javax.validation.constraints.Min;

/**
 * 作品查询条件
 */
@Data
public class ItemQuery {

    private Long categoryId;

    /** 关键词：匹配名称/描述 */
    private String keyword;

    /** 0下架 1上架，不传查全部 */
    private Integer status;

    /** 页码，从1开始 */
    @Min(value = 1, message = "页码至少为1")
    private long page = 1;

    /** 每页条数 */
    @Min(value = 1, message = "每页条数至少为1")
    private long size = 10;
}
