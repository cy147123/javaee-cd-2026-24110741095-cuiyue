-- =====================================================
-- 数据重置脚本：清空所有表并重新写入完整测试数据
-- 适用场景：初始化脚本被执行多次导致数据重复 / 预置账号密码哈希错误 / 需要覆盖各状态字段
-- 执行: mysql -unfmall -p nf_mall < reset-data.sql
-- 重置后账号：admin / 123456（ADMIN，正常）、zhangsan / 123456（USER，正常）、lisi / 123456（USER，禁用）
-- 测试数据覆盖：
--   category 6 条；user 3 条（status=0/1）；item 7 条（6 件在售 status=1 + 1 件下架 status=0）；
--   nf_order 5 条（status=0 待支付 / 1 已支付 / 2 已取消 / 3 已发货 / 4 已完成）；
--   order_item 6 条（含一笔多明细订单）；delivery_info 2 条（订单 4 已发货 / 订单 5 已签收）。
-- 注意：脚本为 UTF-8 无 BOM，导入前请确认客户端连接字符集为 utf8mb4
-- =====================================================
SET NAMES utf8mb4;
USE nf_mall;

SET FOREIGN_KEY_CHECKS = 0;
TRUNCATE TABLE delivery_info;
TRUNCATE TABLE order_item;
TRUNCATE TABLE nf_order;
TRUNCATE TABLE item;
TRUNCATE TABLE category;
TRUNCATE TABLE user;
SET FOREIGN_KEY_CHECKS = 1;

-- 分类
INSERT INTO category (id, name, icon, sort) VALUES
(1, '剪纸艺术', NULL, 1),
(2, '传统刺绣', NULL, 2),
(3, '陶瓷紫砂', NULL, 3),
(4, '皮影木偶', NULL, 4),
(5, '木版年画', NULL, 5),
(6, '漆器竹编', NULL, 6);

-- 用户（密码均为 123456，BCrypt 哈希；lisi 为禁用账号，用于登录拒绝测试）
INSERT INTO user (id, username, password, nickname, role, status) VALUES
(1, 'admin', '$2a$10$sm3HUuqLU./4Ozf./8q4UeUMhHk/wDThzGraTgW9HZ6.XPayv3.ke', '管理员', 'ADMIN', 1),
(2, 'zhangsan', '$2a$10$sm3HUuqLU./4Ozf./8q4UeUMhHk/wDThzGraTgW9HZ6.XPayv3.ke', '张三', 'USER', 1),
(3, 'lisi', '$2a$10$sm3HUuqLU./4Ozf./8q4UeUMhHk/wDThzGraTgW9HZ6.XPayv3.ke', '李四', 'USER', 0);

-- 作品（id 1~6 在售；id 7 下架，用于后台上下架与前台过滤测试）
INSERT INTO item (id, category_id, name, description, price, stock, sales, cover_image, images, status, version) VALUES
(1, 1, '蔚县剪纸·窗花套装', '国家级非遗河北蔚县剪纸，手工点彩染色，迎春窗花六件套。', 68.00, 200, 12, '/upload/cover/jianzhi.jpg', NULL, 1, 0),
(2, 1, '扬州剪纸灯·生肖兔', '扬州非遗剪纸与灯笼工艺结合，生肖主题夜灯。', 128.00, 80, 0, '/upload/cover/jianzhi2.jpg', NULL, 1, 0),
(3, 2, '苏绣团扇·并蒂莲', '苏州绣娘手绣，真丝底料，并蒂莲寓意吉祥美满。', 398.00, 50, 5, '/upload/cover/suxiu.jpg', NULL, 1, 0),
(4, 3, '宜兴紫砂壶·西施壶', '宜兴丁蜀镇原矿紫泥，全手工西施壶 180ml。', 899.00, 30, 2, '/upload/cover/zisha.jpg', NULL, 1, 0),
(5, 3, '景德镇青花瓷杯', '景德镇手工拉坯青花品茗杯，釉色温润。', 158.00, 150, 8, '/upload/cover/qinghua.jpg', NULL, 1, 0),
(6, 4, '陕西皮影摆件·穆桂英', '华州皮影，牛皮雕刻二十四道工序，收藏级摆件。', 268.00, 60, 3, '/upload/cover/piying.jpg', NULL, 1, 0),
(7, 6, '福州脱胎漆器·茶则', '传统脱胎漆艺，髹涂三遍阴干，茶席用具（暂未上架）。', 218.00, 25, 0, NULL, NULL, 0, 0);

-- 订单主表（status 0~4 全覆盖，收货信息与支付时间按状态对应）
INSERT INTO nf_order (id, order_no, user_id, total_amount, status, receiver, phone, address, pay_time, create_time) VALUES
(1, 'N20261228001', 2, 68.00,  0, '张三', '13800000001', '江苏省苏州市姑苏区平江路 12 号', NULL,                 '2026-12-28 10:00:00'),
(2, 'N20261227002', 2, 398.00, 1, '张三', '13800000001', '江苏省苏州市姑苏区平江路 12 号', '2026-12-27 15:20:00', '2026-12-27 15:18:00'),
(3, 'N20261226003', 2, 128.00, 2, '张三', '13800000001', '江苏省苏州市姑苏区平江路 12 号', NULL,                 '2026-12-26 09:30:00'),
(4, 'N20261225004', 2, 1057.00, 3, '张三', '13800000001', '江苏省苏州市姑苏区平江路 12 号', '2026-12-25 11:00:00', '2026-12-25 10:55:00'),
(5, 'N20261220005', 2, 268.00, 4, '张三', '13800000001', '江苏省苏州市姑苏区平江路 12 号', '2026-12-20 16:00:00', '2026-12-20 15:50:00');

-- 订单明细（order_id=4 为多明细订单，price/item_name/image 为下单时快照）
INSERT INTO order_item (id, order_id, item_id, item_name, image, price, quantity) VALUES
(1, 1, 1, '蔚县剪纸·窗花套装',   '/upload/cover/jianzhi.jpg',  68.00,  1),
(2, 2, 3, '苏绣团扇·并蒂莲',     '/upload/cover/suxiu.jpg',    398.00, 1),
(3, 3, 2, '扬州剪纸灯·生肖兔',   '/upload/cover/jianzhi2.jpg', 128.00, 1),
(4, 4, 4, '宜兴紫砂壶·西施壶',   '/upload/cover/zisha.jpg',    899.00, 1),
(5, 4, 5, '景德镇青花瓷杯',      '/upload/cover/qinghua.jpg',  158.00, 1),
(6, 5, 6, '陕西皮影摆件·穆桂英', '/upload/cover/piying.jpg',   268.00, 1);

-- 物流信息（已发货订单 4 与已完成订单 5 各一条，status 1已发货 2已签收）
INSERT INTO delivery_info (order_id, order_no, carrier, tracking_no, status, ship_time) VALUES
(4, 'N20261225004', '顺丰速运', 'SF20261225001234', 1, '2026-12-25 15:30:00'),
(5, 'N20261220005', '京东物流', 'JD20261220005678', 2, '2026-12-20 18:10:00');
