-- ============================================================
-- 增量迁移：为已部署的 nf_mall 库补充物流信息表（可重复执行）
-- 用法：mysql -unfmall -pnfmall123 nf_mall < db/add-delivery-info.sql
-- 全新环境无需执行，db/nfmall.sql 已包含该表
-- ============================================================
SET NAMES utf8mb4;

CREATE TABLE IF NOT EXISTS delivery_info (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_id     BIGINT        NOT NULL COMMENT '订单ID',
    order_no     VARCHAR(32)   NOT NULL COMMENT '订单号',
    carrier      VARCHAR(64)   NOT NULL COMMENT '快递公司',
    tracking_no  VARCHAR(64)   NOT NULL COMMENT '运单号',
    status       TINYINT       NOT NULL DEFAULT 1 COMMENT '1已发货 2已签收',
    ship_time    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '发货时间',
    create_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    update_time  DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_order (order_id),
    KEY idx_order_no (order_no)
) COMMENT '物流信息';
