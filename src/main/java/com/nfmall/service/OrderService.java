package com.nfmall.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.nfmall.entity.NfOrder;
import com.nfmall.model.dto.OrderCreateDTO;
import com.nfmall.model.dto.ShipDTO;
import com.nfmall.model.query.OrderQuery;
import com.nfmall.model.vo.OrderVO;

import java.util.List;

/**
 * 订单服务（核心：防超卖、分布式锁、延迟关单）
 */
public interface OrderService {

    /**
     * 创建订单：
     * Redis Lua 预扣库存 -> 条件更新 DB 库存（防超卖兜底）-> 保存订单 -> 发送延迟关单消息
     */
    OrderVO createOrder(Long userId, OrderCreateDTO dto);

    /** 模拟支付成功 */
    void pay(String orderNo, Long userId);

    /** 用户主动取消订单 */
    void cancel(String orderNo, Long userId);

    /**
     * 关闭超时未支付订单（延迟队列消费/兜底任务调用）：
     * 校验状态 -> 取消订单 -> 回补 Redis 与 DB 库存
     */
    void closeOrder(String orderNo);

    /** 查询超过指定分钟数仍未支付的订单（供关单补偿任务调用，避免任务层直连 Mapper） */
    List<NfOrder> listTimeoutUnpaid(int minutes);

    /** 后台发货（默认物流信息） */
    void ship(Long orderId);

    /** 后台发货（可指定快递公司与运单号，并写入 delivery_info） */
    void ship(Long orderId, ShipDTO dto);

    /** 用户订单分页 */
    IPage<OrderVO> pageForUser(Long userId, OrderQuery query);

    /** 后台订单分页 */
    IPage<OrderVO> pageForAdmin(OrderQuery query);

    /** 订单详情（含明细） */
    OrderVO detail(String orderNo, Long userId);
}
