# 架构决策记录（ADR）

## ADR-001：采用 Spring Boot 2.7.18（WAR 打包）而非原生 SSM

- **状态**：已采纳
- **背景**：课程基线为 Java EE 8（`javax.*`）与 JDK 8；需交付可独立运行、可外置部署的 Web 工程。
- **决策**：使用 Spring Boot 2.7.18（支持 JDK 8 的最终版本）+ MyBatis-Plus 3.5.3.2，打 WAR 包部署到外置 Tomcat。
- **备选方案与放弃理由**：
  - 原生 SSM（Spring 5 + SpringMVC + MyBatis）：需手工维护大量 XML 与依赖版本，事务、连接池与统一异常样板代码多，不利于把时间投入业务规则与质量验证。
  - Spring Boot 3.x：最低要求 JDK 17 且迁移至 `jakarta.*`，与课程 Java EE 8 / JDK 8 基线冲突。
- **代价与应对**：内嵌容器依赖 `spring-boot-starter-tomcat`、`tomcat-embed-el` 设为 `provided`，避免与外置 Tomcat 8.5 的 Servlet 3.1 / EL 实现冲突；本地 `java -jar` 仍可用 `WEB-INF/lib-provided` 运行。

## ADR-002：库存扣减采用 Redis Lua 原子脚本 + 数据库兜底

- **状态**：已采纳
- **背景**：高并发下单需防止超卖，且需支撑超时未支付订单归还库存。
- **决策**：`RedisManager` 用 Lua 脚本原子完成"判断库存 → 扣减"；下单成功后写库；超时关单归还库存；另有 `OrderCloseTask` 每 5 分钟扫描 `nf_order` 兜底关单。
- **备选方案与放弃理由**：
  - 仅用数据库乐观锁（`version` 字段）：需要行锁竞争与失败重试，高并发下数据库压力大；库存热点行争用明显。
  - 仅用 `synchronized` 本地锁：单 JVM 有效，多实例部署失效。
- **代价与应对**：Redis 与 MySQL 之间存在短暂不一致窗口，通过幂等键、事务边界与兜底任务收敛；Redis 不可用时定时任务捕获 `DataAccessException` 仅告警一次，避免刷爆日志。

## ADR-003：JWT 无状态认证而非 HttpSession

- **状态**：已采纳
- **背景**：前后端分离静态页面 + REST API，需要跨请求鉴权与角色校验。
- **决策**：登录签发 HS256 JWT（`JwtUtil`，密钥由 `JWT_SECRET` 环境变量覆盖，24 小时有效），前端 `Authorization: Bearer` 携带；`SecurityConfig` 对所有接口施加登录校验、对 `/admin/**` 与 `/app.html` 施加 `ROLE_ADMIN` 校验，未认证接口返回 HTTP 401、越权返回 HTTP 403。由于 JWT 保存在 localStorage，浏览器页面导航不会自动携带 Authorization 头，登录时由服务端额外汇发 `NF_TOKEN` HttpOnly Cookie（`Path=/nfmall`、`SameSite=Lax`），`JwtAuthenticationFilter` 仅对非 `/api/**`、`/admin/**` 的页面请求回退读取该 Cookie，使 `/`、`/shop.html`、`/app.html` 等页面在服务端渲染前即可统一拦截：未登录 302 跳转 `index.html`，USER 访问 `app.html` 302 跳转 `shop.html?forbidden=1`；退出登录调用 `/api/auth/logout` 清除 Cookie。
- **备选方案与放弃理由**：
  - HttpSession：依赖容器会话复制，水平扩展需额外方案；与无状态 API 设计不符。
  - 仅前端 JS 路由守卫：页面 HTML 仍可被未登录用户直接打开，且角色判断可被篡改 localStorage 绕过，不作为唯一防线。
- **代价与应对**：令牌签发后无法主动作废，通过禁用用户状态校验与较短有效期降低风险；页面 Cookie 仅用于页面请求且 HttpOnly + SameSite=Lax，接口不接受 Cookie 鉴权，避免 CSRF 风险扩大。

## ADR-004：外置 Tomcat 8.5.100 部署而非内嵌容器直接运行

- **状态**：已采纳（并如实登记与课程建议 Tomcat 9 的基线差异）
- **背景**：目标虚拟机已安装 Tomcat 8.5.100，课程要求理解 WAR 部署流程与容器差异。
- **决策**：`spring-boot-starter-tomcat` 设为 `provided`，由外置 Tomcat 提供 Servlet 容器；`deploy/setenv.sh` 显式指定 JDK 8、prod profile、UTF-8 与 GMT+8。
- **备选方案与放弃理由**：
  - 仅 `java -jar` 运行内嵌容器：无法练习外置容器部署与 `server.xml` 端口管理，且偏离课程实验的 Tomcat 部署链路。
  - 升级虚拟机到 Tomcat 9：需要改动既有虚拟机环境，且 8.5 与 9 同属 `javax.*`，不影响课程 Java EE 8 基线。
- **代价与应对**：与课程建议的 Tomcat 9 存在主版本差异，已在 `README.md` 与部署说明中如实登记；全仓无 Tomcat 10+ / `jakarta.*`。
