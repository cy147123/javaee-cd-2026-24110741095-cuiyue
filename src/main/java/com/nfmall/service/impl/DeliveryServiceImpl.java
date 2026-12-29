package com.nfmall.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.nfmall.entity.DeliveryInfo;
import com.nfmall.mapper.DeliveryInfoMapper;
import com.nfmall.model.vo.DeliveryVO;
import com.nfmall.service.DeliveryService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 物流信息服务实现
 */
@Service
@RequiredArgsConstructor
public class DeliveryServiceImpl implements DeliveryService {

    private final DeliveryInfoMapper deliveryInfoMapper;

    @Override
    public DeliveryVO getByOrderId(Long orderId) {
        if (orderId == null) {
            return null;
        }
        DeliveryInfo info = deliveryInfoMapper.selectOne(
                new LambdaQueryWrapper<DeliveryInfo>().eq(DeliveryInfo::getOrderId, orderId));
        return toVO(info);
    }

    @Override
    public DeliveryVO getByOrderNo(String orderNo) {
        if (orderNo == null || orderNo.trim().isEmpty()) {
            return null;
        }
        DeliveryInfo info = deliveryInfoMapper.selectOne(
                new LambdaQueryWrapper<DeliveryInfo>().eq(DeliveryInfo::getOrderNo, orderNo));
        return toVO(info);
    }

    @Override
    public DeliveryVO create(Long orderId, String orderNo, String carrier, String trackingNo) {
        DeliveryVO existing = getByOrderId(orderId);
        if (existing != null) {
            return existing;
        }
        DeliveryInfo info = new DeliveryInfo();
        info.setOrderId(orderId);
        info.setOrderNo(orderNo);
        info.setCarrier(carrier == null || carrier.trim().isEmpty() ? "顺丰速运" : carrier.trim());
        info.setTrackingNo(trackingNo == null || trackingNo.trim().isEmpty()
                ? "NF" + orderNo + String.format("%04d", ThreadLocalRandom.current().nextInt(10000))
                : trackingNo.trim());
        info.setStatus(1);
        info.setShipTime(LocalDateTime.now());
        deliveryInfoMapper.insert(info);
        return toVO(info);
    }

    private DeliveryVO toVO(DeliveryInfo info) {
        if (info == null) {
            return null;
        }
        DeliveryVO vo = new DeliveryVO();
        BeanUtils.copyProperties(info, vo);
        vo.setStatusDesc(Integer.valueOf(2).equals(info.getStatus()) ? "已签收" : "已发货");
        return vo;
    }
}
