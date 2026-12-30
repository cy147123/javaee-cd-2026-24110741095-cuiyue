package com.nfmall.controller.admin;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nfmall.common.result.Result;
import com.nfmall.model.dto.ShipDTO;
import com.nfmall.model.query.OrderQuery;
import com.nfmall.model.vo.OrderVO;
import com.nfmall.service.OrderService;
import javax.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台 - 订单管理
 */
@RestController
@RequestMapping("/admin/orders")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderController {

    private final OrderService orderService;

    /** 订单分页 */
    @GetMapping
    public Result<IPage<OrderVO>> page(@Valid OrderQuery query) {
        return Result.success(orderService.pageForAdmin(query));
    }

    /** 订单详情 */
    @GetMapping("/{orderNo}")
    public Result<OrderVO> detail(@PathVariable String orderNo) {
        return Result.success(orderService.detail(orderNo, null));
    }

    /** 发货（可传快递公司与运单号，不传则默认顺丰并自动生成运单号） */
    @PostMapping("/{id}/ship")
    public Result<Void> ship(@PathVariable Long id, @RequestBody(required = false) @Valid ShipDTO dto) {
        orderService.ship(id, dto);
        return Result.success();
    }
}
