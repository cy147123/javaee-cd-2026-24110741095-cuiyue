# AI 使用日志（AI_LOG.md）

> 依据《Java EE及高级开发课程设计》设计方案第七部分 L2 级留痕要求逐条记录。  
> 工具：WorkBuddy / CodeBuddy（AI 编程助手）。每条记录包含时间、工具、目的、提示要点、产出摘要、采纳与修改情况。

| 序号 | 时间 | 工具 | 级别 | 目的 | 提示要点 | 产出摘要 | 采纳与修改情况 |
|---|---|---|---|---|---|---|---|
| 1 | 2026-11-03 | WorkBuddy | L2 | 排查商品详情页封面 404 裂图 | 对比列表页与详情页图片路径解析，定位覆盖 `coverImage` 的代码路径 | 定位 `shop.js` `detailVM()` 直接用原始 `coverImage` 缺 `/nfmall` 前缀；建议统一走 `assetUrl()` 并加 `onerror` 回退 | 已采纳：修改 `detailVM()` 与画廊主图回退，本地 `/nfmall` 子上下文截图验证 |
| 2 | 2026-11-03 | WorkBuddy | L2 | 补齐详情页工序/工坊/细节实拍图 | 按门类生成工序/工坊场景图，按商品生成细节图，接入画廊 | 8 张场景图 + 6 张细节图，按 `CAT_META` 门类配置与封面文件名推导接入 | 已采纳并调整：裁剪水印、压缩为 JPG，放入 `resources/upload/scene/` 与 `detail/`，加 `onerror` 兜底 |
| 3 | 2026-12-03 | WorkBuddy | L2 | 面向 Ubuntu 22.04 / JDK 8 / Maven 3.8.8 虚拟机做兼容整改 | 审计依赖、编码、配置、SQL 与部署脚本，识别冲突项 | 内嵌 Tomcat 改 `provided`、补 `commons-pool2`、对齐 Lombok、配置环境变量化、SQL UTF8MB4、重写部署脚本（实际文件：`deploy/deploy.sh`、`vm-setup.sh`、`setenv.sh`、`verify.sh`、`load-env.sh`、`env.example`、`upload-and-deploy.ps1` 与 `DEPLOY.md`） | 已采纳并修改：全部改动经 `mvn clean package` 与 JDK 8 冒烟启动验证；`OrderCloseTask` 增加 Redis 不可用降噪 |
| 4 | 2026-12-28 | WorkBuddy | L2 | 修复后台作品浏览封面空白与查询按钮宽度不一致 | 定位后台商品卡图片路径与 `.toolbar` 样式 | 发现 `app.js` 直接用 `it.coverImage` 缺 `/nfmall` 前缀；查询按钮无固定宽度 | 已采纳并修改：新增 `assetUrl()`、`<img class="cover-img">` + 渐变兜底、`.query-btn` 与搜索框等宽 240px，同步资源版本号 |
| 5 | 2026-12-28 | WorkBuddy | L2 | 迁移项目至课程设计仓库并补齐 `docs/` 规范文档 | 按四份课程设计文档与班级通知整理目录与文档要素 | 生成需求规格说明书、架构设计说明书、ADR、数据库设计说明书、接口清单、测试用例集、测试报告模板（实际文件位于 `docs/需求/`、`docs/设计/`、`docs/测试/` 与根目录 `DEPLOY.md`） | 已采纳并逐条核对：文档内容全部基于现有代码/表结构；题目编号与测试结果留待本人核实后补填，未编造 |
| 6 | 2026-12-28 | WorkBuddy | L2 | 补充匠人肖像、修正月白色块、经营概览可视化 | 匠人档案无人物图、月白色块不可见、经营数据需要图表 | 新增 3 张匠人示意肖像与 `portraitImg()`；月白调整为 `#C6D9E2` 并增强色块边框；`viewAdminDashboard()` 增加分类条形图与订单状态环形图（纯 CSS/SVG） | 已采纳并截图验证；人物图为按虚构档案设定生成的示意肖像，答辩如实说明 |
| 7 | 2026-12-28 | WorkBuddy | L2 | 统一访问控制：全站先登录、USER 禁入后台、ADMIN 可访前后台 | 审查登录校验、路由权限与角色判断漏洞并统一修复 | 发现 `shop.html` 无登录守卫、前台接口公开、`app.html` 仅前端判断、未认证响应为 HTTP 200；改为服务端页面网关（HttpOnly Cookie）+ 接口 Bearer 鉴权（HTTP 401/403）+ 前端过期/角色兜底；新增 `AuthCookies`、`WebRequestUtil`、`/api/auth/logout`、`AuthCookieTest`、前台 `#/orders` | 已采纳：curl 实测未登录页面 302、USER 访问 `app.html` 302 回前台、USER 调 `/admin/items` 403、Cookie 调接口 401、ADMIN 可访前后台；`AuthCookieTest` 2/2 通过 |
| 8 | 2026-12-28 | WorkBuddy | L2 | 回应第 1 次教师评语：补齐测试数据并对齐数据库文档 | 核对 `db/reset-data.sql` 状态示例与 `docs/设计/数据库设计说明书.md` 字段说明 | 核实 Redis 购物车/BCrypt/RedisManager/OrderCloseTask/deploy 脚本/DEPLOY.md 在 `2252322` 均已存在；本轮补齐 `reset-data.sql` 各状态示例数据（禁用用户、下架作品、5 种订单状态与明细），修正 ER 图 `unit_price→price` 及缺失字段，当时库中无 `delivery_info` 表（后续按需求补充物流表，见第 15 条），并同步 `TC-I01/I02` | 已采纳：Python 校验 5 张表 INSERT 列名/值个数与 DDL 一致、UTF-8 无 BOM + LF；虚拟机导入后状态分布核验通过 |
| 9 | 2026-12-29 | WorkBuddy | L2 | 虚拟机实测并回填测试报告，修正部署健康检查口径 | 执行 JUnit、部署验证脚本与权限/数据冒烟脚本，记录真实结果 | `OrderServiceTest` 3/3 + `AuthCookieTest` 2/2 通过；`deploy/verify.sh` 由 FAIL=1 修正为 PASS=11 FAIL=0（登录页 200 + 未登录 401）；冒烟 16 项全符合预期；按真实结果回填 `docs/测试/测试报告.md`，未执行 20 条用例保留待执行 | 已采纳并修改：不预填未跑出的结论；缺陷回归率按真实 3/5=60% 登记，待补 BUG-01/02 的 UI 回归 |
| 10 | 2026-12-29 | WorkBuddy | L2 | 完成 BUG-01 / BUG-02 虚拟机浏览器 UI 回归 | 根据学生提供的虚拟机浏览器截图核对详情页封面、画廊与后台查询栏 | `shop.html#/product/1` 主图与缩略图正常、`app.html#/items` 7 件封面与 240px 等宽查询栏正常，分类筛选与购物袋页面亦正常 | 已采纳：更新 `docs/测试/测试报告.md` 缺陷回归为 5/5=100%，达到课程 ≥80% 目标 |
| 11 | 2026-12-29 | WorkBuddy | L2 | 修复首页/非遗志「工坊」显示程序化纹样而非真实图片 | 根据学生截图定位首页非遗志故事带、非遗志封面与本期阅读卡片的 `artwork()` 占位调用 | 新增蓝印花布工坊场景图 `resources/upload/scene/dye-workshop.jpg`（1200×800 JPG），在 `static/js/shop.js` 新增 `sceneImg()` 真实图优先 + 纹样兜底，替换 3 处占位；静态资源版本统一升为 `?v=20261229` | 已采纳：主项目与课程仓库同步、`mvn clean package` 通过，虚拟机三处截图回归 PASS（BUG-06）；工坊图为按场景生成的示意图片，答辩如实说明 |
| 12 | 2026-12-29 | WorkBuddy | L2 | 补齐 README Redis 指引与 `docs/测试/安全自查表.md` | 按课程设计模块四要求核查 SQL 注入、越权、敏感信息、日志与可观测性，并核对 Redis 实际配置键 | README 新增 Redis 安装/密码/环境变量映射/故障排查；安全自查表按 4 大类 16 项逐条给出源码路径与实测证据，如实登记 R-01~R-04 四项已知风险（禁用用户旧令牌、默认密钥、CORS 通配符、前端转义） | 已采纳：未修改业务代码，仅补文档与风险台账；动态安全用例 `TC-S01~S04` 等仍保留待执行 |
| 13 | 2026-12-29 | WorkBuddy | L2 | 真实执行剩余 20 条手工用例并登记新缺陷 | 对运行中的虚拟机 `http://192.168.182.129:8081/nfmall` 逐条发起 HTTP 请求并断言响应码、库存与订单状态，并由本人在虚拟机停 Redis 验证 TC-S04 | 31 条全部执行完毕（27 PASS / 4 FAIL）；发现 BUG-07（详情缓存 30 分钟未失效导致库存与列表不一致）、BUG-08（>10MB 上传返回 500）、BUG-09（非法分页 `size=-1` 未校验）、BUG-10（Redis 停止时提示笼统且请求异常打印完整堆栈）；修正测试脚本中 TC-I07 的编辑/查询顺序后复测 PASS | 已采纳：按真实结果回填 `docs/测试/测试报告.md`，不预填未跑结论；`OrderCloseTask` 降噪已生效且 Redis 已恢复 `PONG` |
| 14 | 2026-12-29 | WorkBuddy | L2 | 修复 BUG-07~10 并在虚拟机完成回归 | 依据 4 条 FAIL 用例定位缓存失效、上传异常、分页校验与 Redis 故障处理，部署新 war 后逐条复测并停 Redis 核对日志 | `RedisManager` 新增 `evictItemDetail()` 并在下单/取消/回滚处调用；`GlobalExceptionHandler` 增加 `MaxUploadSizeExceededException`（400）与 Redis 连接/超时异常（503，仅告警一行）；`ItemQuery/OrderQuery` 加 `@Min(1)` + 控制器 `@Valid`；`application-*.yml` 降低 Lettuce `ConnectionWatchdog` 日志级别 | 已采纳：两项目同步、`mvn clean package` 通过、`AuthCookieTest` 2/2 PASS；虚拟机回归 TC-O02/TC-S01~S04 全部 PASS，31/31 用例通过、缺陷回归率 10/10 = 100% |
| 15 | 2026-12-30 | WorkBuddy | L2 | 补齐文创电商平台的发货物流功能 | 依据用户要求与教师评语「若需要物流则在需求文档补充物流相关用例」，按现有分层补齐数据库/服务/接口/前后台与文档 | 新增 `delivery_info` 表与增量迁移脚本、`DeliveryInfo`/`DeliveryMapper`/`DeliveryVO`/`ShipDTO`/`DeliveryService`；发货在事务内写物流并支持录入快递公司与运单号；`OrderVO` 附带 `delivery`，前台「我的订单」与 `GET /api/orders/{orderNo}/delivery` 展示物流；同步需求 FR-10/UC-06、数据库/接口/测试用例文档 | 已采纳：两项目同步、`mvn clean package` 通过、`AuthCookieTest` 2/2 PASS；虚拟机执行增量 SQL 并部署后 TC-D01~D03 全部 PASS（34/34 用例通过） |

## 未采纳/本人调整说明

- 未采用 AI 建议的"一次性导入全部文件并压缩提交"方式：课程设计要求提交节奏与分支/PR 留痕，故按模块拆分提交。
- 测试报告仅回填 2026-12-29 在虚拟机真实执行的结果；未执行的 20 条用例保留待执行状态，由本人后续补跑，避免伪造数据。
- 所有 AI 生成的代码与文档均经本人阅读、修改与构建验证；答辩中可说明调用链与取舍理由。
