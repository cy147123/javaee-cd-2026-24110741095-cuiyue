# AI 使用日志（AI_LOG.md）

> 依据《Java EE及高级开发课程设计》设计方案第七部分 L2 级留痕要求逐条记录。  
> 工具：WorkBuddy / CodeBuddy（AI 编程助手）。每条记录包含时间、工具、目的、提示要点、产出摘要、采纳与修改情况。

| 序号 | 时间 | 工具 | 级别 | 目的 | 提示要点 | 产出摘要 | 采纳与修改情况 |
|---|---|---|---|---|---|---|---|
| 1 | 2026-11-03 | WorkBuddy | L2 | 排查商品详情页封面 404 裂图 | 对比列表页与详情页图片路径解析，定位覆盖 `coverImage` 的代码路径 | 定位 `shop.js` `detailVM()` 直接用原始 `coverImage` 缺 `/nfmall` 前缀；建议统一走 `assetUrl()` 并加 `onerror` 回退 | 已采纳：修改 `detailVM()` 与画廊主图回退，本地 `/nfmall` 子上下文截图验证 |
| 2 | 2026-11-03 | WorkBuddy | L2 | 补齐详情页工序/工坊/细节实拍图 | 按门类生成工序/工坊场景图，按商品生成细节图，接入画廊 | 8 张场景图 + 6 张细节图，按 `CAT_META` 门类配置与封面文件名推导接入 | 已采纳并调整：裁剪水印、压缩为 JPG，放入 `resources/upload/scene/` 与 `detail/`，加 `onerror` 兜底 |
| 3 | 2026-12-03 | WorkBuddy | L2 | 面向 Ubuntu 22.04 / JDK 8 / Maven 3.8.8 虚拟机做兼容整改 | 审计依赖、编码、配置、SQL 与部署脚本，识别冲突项 | 内嵌 Tomcat 改 `provided`、补 `commons-pool2`、对齐 Lombok、配置环境变量化、SQL UTF8MB4、重写部署脚本 | 已采纳并修改：全部改动经 `mvn clean package` 与 JDK 8 冒烟启动验证；`OrderCloseTask` 增加 Redis 不可用降噪 |
| 4 | 2026-12-28 | WorkBuddy | L2 | 修复后台作品浏览封面空白与查询按钮宽度不一致 | 定位后台商品卡图片路径与 `.toolbar` 样式 | 发现 `app.js` 直接用 `it.coverImage` 缺 `/nfmall` 前缀；查询按钮无固定宽度 | 已采纳并修改：新增 `assetUrl()`、`<img class="cover-img">` + 渐变兜底、`.query-btn` 与搜索框等宽 240px，同步资源版本号 |
| 5 | 2026-12-28 | WorkBuddy | L2 | 迁移项目至课程设计仓库并补齐 `docs/` 规范文档 | 按四份课程设计文档与班级通知整理目录与文档要素 | 生成需求规格说明书、架构设计说明书、ADR、数据库设计说明书、接口清单、测试用例集、测试报告模板 | 已采纳并逐条核对：文档内容全部基于现有代码/表结构；题目编号与测试结果留待本人核实后补填，未编造 |
| 6 | 2026-12-28 | WorkBuddy | L2 | 补充匠人肖像、修正月白色块、经营概览可视化 | 匠人档案无人物图、月白色块不可见、经营数据需要图表 | 新增 3 张匠人示意肖像与 `portraitImg()`；月白调整为 `#C6D9E2` 并增强色块边框；`viewAdminDashboard()` 增加分类条形图与订单状态环形图（纯 CSS/SVG） | 已采纳并截图验证；人物图为按虚构档案设定生成的示意肖像，答辩如实说明 |
| 7 | 2026-12-28 | WorkBuddy | L2 | 统一访问控制：全站先登录、USER 禁入后台、ADMIN 可访前后台 | 审查登录校验、路由权限与角色判断漏洞并统一修复 | 发现 `shop.html` 无登录守卫、前台接口公开、`app.html` 仅前端判断、未认证响应为 HTTP 200；改为服务端页面网关（HttpOnly Cookie）+ 接口 Bearer 鉴权（HTTP 401/403）+ 前端过期/角色兜底；新增 `AuthCookies`、`WebRequestUtil`、`/api/auth/logout`、`AuthCookieTest`、前台 `#/orders` | 已采纳：curl 实测未登录页面 302、USER 访问 `app.html` 302 回前台、USER 调 `/admin/items` 403、Cookie 调接口 401、ADMIN 可访前后台；`AuthCookieTest` 2/2 通过 |

## 未采纳/本人调整说明

- 未采用 AI 建议的"一次性导入全部文件并压缩提交"方式：课程设计要求提交节奏与分支/PR 留痕，故按模块拆分提交。
- 测试报告中的测试结果、题目编号、平台评语回应均保留待填状态，由本人执行与核对后填写，避免伪造数据。
- 所有 AI 生成的代码与文档均经本人阅读、修改与构建验证；答辩中可说明调用链与取舍理由。
