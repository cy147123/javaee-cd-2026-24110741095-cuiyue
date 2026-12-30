# 非遗文创作品展示与电商（NfMall）

《Java EE及高级开发课程设计》独立课程设计项目：非遗文创作品的展示、分类、购物车、下单支付与后台管理。

| 项目信息 | 内容 |
|---|---|
| 仓库名称 | `javaee-cd-2026-24110741095-cuiyue` |
| 学号 / 姓名 | 24110741095 / 崔越 |
| 题目编号 | `AX.17B` |
| 题目名称 | 非遗文创作品展示与电商 |
| 题目给定范围 | 作品 / 分类 / 下单 / 后台 |
| 难度级别 | 综合 |

> 部署形态：Windows 宿主机开发打包 → SSH 上传完整工程包 → VMware Ubuntu-Server 22.04（OpenJDK 1.8.0_514 / Maven 3.8.8 / Tomcat 8.5）运行。

## AI 工具使用声明

本项目为 AI 友好型课程设计，开发过程中使用了 AI 编程助手（WorkBuddy / CodeBuddy）协助：报错定位与路径排查、部署脚本与兼容配置整改、静态页面样式与图片路径修复、课程设计文档骨架整理、工程迁移与规范核对。L2 级实质性协作（架构与配置整改、核心逻辑修复、文档撰写）已逐条记录于 [AI_LOG.md](AI_LOG.md)；所有提交内容均经本人复核、修改与测试，能够说明调用链与设计取舍。

> **部署方式入口**：「从 `git clone` 开始、在一台全新 Ubuntu 虚拟机上独立复现」的完整步骤见 [DEPLOY.md](DEPLOY.md)；配置模板与部署后验证脚本分别见 `deploy/env.example`、`deploy/verify.sh`。

## 技术栈

| 层次 | 技术 |
|------|------|
| 课程基线 | Java EE 8 / `javax.servlet.*`、`javax.servlet.jsp.*`、`javax.servlet.http.*`；建议 Tomcat 9、JDK 8 或 11、Maven 3.8+、MySQL 8 |
| 框架 | Spring Boot 2.7.18（JDK 8 兼容最终版，javax API） |
| 打包 | WAR（外置 Tomcat 8 部署，亦可 java -jar 独立运行） |
| ORM | MyBatis-Plus 3.5.3.2（分页插件 + 乐观锁插件） |
| 数据库 | MySQL 8 |
| 缓存 | Redis（Lua 预扣库存、分布式锁、购物车、详情缓存、延迟关单队列） |
| 安全 | Spring Security 5.7 + JWT（无状态，/admin/** 需 ADMIN 角色）+ 页面访问网关（登录后下发 HttpOnly Cookie，统一拦截未登录与越权页面） |
| 认证 | JJWT 0.11.5 |

> **基线差异如实登记**：项目实际部署在外置 Tomcat 8.5.100（Servlet 3.1，仍属 `javax.*` 命名空间），与课程建议的 Tomcat 9 存在主版本差异；内嵌 Tomcat 依赖为 `provided`，故不与容器冲突。全仓未使用 Tomcat 10+、`jakarta.*` 或 Jakarta EE 9+，也未把项目改造成 Jakarta 版本。详见 [DEPLOY.md 第 13 节](DEPLOY.md)。

## 项目结构

```
javaee-cd-2026-24110741095-cuiyue/
├── README.md                   # 题目信息、技术栈、运行步骤、接口清单、AI 声明
├── DEPLOY.md                   # 完整复现与故障排查手册
├── AI_LOG.md                   # AI 协作留痕（时间/工具/目的/提示要点/采纳与修改）
├── pom.xml                     # Maven 构建（JDK 8 / Spring Boot 2.7.18 / WAR）
├── db/                         # 建库脚本、数据重置脚本与增量迁移脚本
│   ├── nfmall.sql              # 建库、建表、账号与种子作品（含 delivery_info 表）
│   ├── reset-data.sql          # 数据重置（6 分类/3 用户/7 作品/5 订单/2 物流）
│   └── add-delivery-info.sql   # 已部署旧库的增量迁移脚本（可重复执行）
├── docs/
│   ├── 需求/                   # 需求规格说明书、用例描述
│   ├── 设计/                   # 架构设计、数据库设计、接口清单、ADR
│   ├── 测试/                   # 测试用例集、测试报告、安全自查表
│   ├── 答辩/                   # 答辩 PPT、系统演示脚本、AI 使用说明、答辩前检查清单、平台回复稿、彩排记录与真实界面截图
│   ├── 过程/                   # 架构评审记录、中期检查一整改计划、评语整改台账、PR 评审记录
│   └── 工程总结报告.md          # 工程过程复盘、质量证据与改进计划
├── deploy/                     # 一键初始化、部署、验证与配置模板
├── src/
│   ├── main/java/com/nfmall/   # 分层源码
│   ├── main/resources/         # 配置、Mapper、静态页面、内置图片
│   │   └── static/regions/     # 行政区划数据（省市区县街道 + 分省村居，结算页按需加载）
│   └── test/java/              # 单元测试与并发测试
└── .gitignore                  # 排除编译产物、IDE、本地配置与密钥
```

后端包结构：

```
src/main/java/com/nfmall
├── NfMallApplication.java      # SpringBoot 启动类
├── common                      # 公共模块
│   ├── constant                # OrderStatus, ResultCode
│   ├── exception               # BizException, GlobalExceptionHandler
│   ├── result                  # Result.java 统一响应体
│   ├── annotation              # @Idempotent 幂等注解
│   ├── aspect                  # IdempotentAspect
│   ├── constant                # OrderStatus, ResultCode（上）
│   └── utils                   # JwtUtil, RedisUtil, UserContext, AuthCookies, WebRequestUtil, JacksonUtil
├── config                      # 配置类模块
│   ├── MybatisPlusConfig       # 分页插件、乐观锁插件
│   ├── RedisConfig             # Redis 序列化配置
│   ├── WebMvcConfig            # 上传资源映射（同源部署不开放跨域）
│   ├── SecurityConfig          # Spring Security 权限配置
│   └── JwtAuthenticationFilter # JWT 认证过滤器（Cookie 页面网关 + Bearer 接口鉴权）
├── controller
│   ├── front                   # 前台 API (/api/**)
│   └── admin                   # 后台 API (/admin/**)
├── service / service.impl      # 业务逻辑层（含 ItemService、OrderService、CartService、DeliveryService、UserService）
├── manager                     # 通用能力层：RedisManager(防超卖Lua/锁/延迟队列)、MqProducer(延迟关单)、OssManager(上传)
├── task                        # OrderCloseTask 订单自动关单
├── mapper                      # 数据访问层（含 DeliveryInfoMapper）
├── entity                      # 数据库实体（PO，含 DeliveryInfo）
└── model                       # dto（含 ShipDTO）/ vo（含 DeliveryVO）/ query
```

## 快速开始（本地开发）

1. 安装并启动 MySQL 8 与 Redis。
2. 执行数据库脚本：`db/nfmall.sql`（全新环境自带 `delivery_info` 表）；已部署旧库只需补执行一次 `db/add-delivery-info.sql`。
3. 修改 `application-dev.yml` 中的数据库/Redis 账号密码（也可用环境变量 `DB_*`、`REDIS_*` 覆盖，见下方「Redis 安装与配置指引」）。
4. 启动：IDEA 直接运行 `NfMallApplication`，或 `mvn spring-boot:run`。
5. 初始账号（密码均为 `123456`）：`admin`（管理员）、`zhangsan`（普通用户）。

## Redis 安装与配置指引

### 1. Redis 在本项目中的作用

Redis 不是可选组件：购物车、下单防超卖与自动关单均依赖它。默认连接本机 `127.0.0.1:6379`、库 `0`、无密码。

| 功能 | 实现位置 | Redis 键 / 结构 |
|---|---|---|
| 购物车 | `CartServiceImpl` | Hash `cart:user:{userId}` |
| 商品详情缓存 | `ItemServiceImpl` | String `cache:item:detail:{id}`（写/改/删作品时同步失效） |
| 原子预扣库存 + 分布式锁 | `RedisManager`（Lua 脚本） | String `stock:item:{itemId}`、`lock:{key}` |
| 下单幂等 | `IdempotentAspect`（SETNX） | String `idempotent:{userId}:{token}` |
| 延迟关单队列 | `RedisManager` + `OrderCloseTask` | ZSet `mq:order:close:delay`（15 分钟超时） |

> 序列化配置见 `src/main/java/com/nfmall/config/RedisConfig.java`：key 用 String，value 用带类型信息的 JSON。工程**没有** `application-redis.yml`，Redis 参数统一写在 `application-dev.yml` 与 `application-prod.yml` 中。

### 2. Ubuntu 22.04 虚拟机安装与启动

```bash
sudo apt update
sudo apt install -y redis-server
sudo systemctl enable --now redis-server
sudo systemctl status redis-server --no-pager
redis-cli ping                    # 输出 PONG 表示正常
```

默认只监听 `127.0.0.1` 且 `protected-mode yes`，同机部署的 Tomcat 可直连，无需暴露到公网。若 `apt update` 因后台 `unattended-upgrades` 占用锁而长时间卡住，先 `Ctrl+C` 中断，执行 `sudo systemctl stop unattended-upgrades && sudo systemctl disable unattended-upgrades`，再重试。

### 3. 可选：设置访问密码

同机部署可不设密码；如需设置，编辑 `/etc/redis/redis.conf`：

```conf
requirepass your_redis_password
```

```bash
sudo systemctl restart redis-server
redis-cli -a your_redis_password ping   # 输出 PONG
```

> 若启用密码，`deploy/vm-setup.sh` 中的 `redis-cli ping` 未带 `-a` 会打印「Redis 未响应」警告，属脚本检查口径限制；以手动 `redis-cli -a ... ping` 结果为准，应用是否能连上以 Tomcat 日志为准。

### 4. 项目配置项与环境变量映射

`application-dev.yml` / `application-prod.yml` 中的占位符与环境变量一一对应。生产环境示例（与仓库内 `application-prod.yml` 一致）：

```yaml
spring:
  redis:
    host: ${REDIS_HOST:localhost}
    port: ${REDIS_PORT:6379}
    password: ${REDIS_PASSWORD:}
    database: 0
    timeout: 3000
    lettuce:
      pool:
        max-active: 8
        max-idle: 4
        min-idle: 1
```

开发环境 `application-dev.yml` 仅连接池规模不同（`max-active: 16` / `max-idle: 8` / `min-idle: 2`），其余一致。

| 配置项 | 环境变量 | 默认值（prod） | 说明 |
|---|---|---|---|
| `spring.redis.host` | `REDIS_HOST` | `localhost` | Redis 地址 |
| `spring.redis.port` | `REDIS_PORT` | `6379` | Redis 端口 |
| `spring.redis.password` | `REDIS_PASSWORD` | 空 | 与 `requirepass` 一致；无密码留空 |
| `spring.redis.database` | — | `0` | 数据库编号 |
| `spring.redis.timeout` | — | `3000` | 连接超时（毫秒） |
| `spring.redis.lettuce.pool.*` | — | `max-active: 8` / `max-idle: 4` / `min-idle: 1` | 连接池，依赖 `commons-pool2` |

开发时（IDEA 直接运行 `NfMallApplication`，默认 dev profile）可在运行配置的 Environment variables 中填 `REDIS_HOST`、`REDIS_PORT`、`REDIS_PASSWORD`；不改则使用本机默认 `localhost:6379` 无密码。

### 5. 虚拟机外置 Tomcat 的注入方式

推荐通过外置配置模板传入，避免把密码写进代码或 war：

```bash
cp deploy/env.example deploy/.env      # .env 已在 .gitignore 中，禁止提交
# 编辑 deploy/.env：填写 REDIS_HOST / REDIS_PORT / REDIS_PASSWORD
source deploy/load-env.sh              # 把 .env 变量导出到当前 shell
TOMCAT_HOME=$TOMCAT_HOME APP_PORT=8081 bash deploy/vm-setup.sh
```

`deploy/setenv.sh` 会被安装到 `$TOMCAT_HOME/bin/setenv.sh`，其中已默认导出 `REDIS_HOST`、`REDIS_PORT`（`REDIS_PASSWORD` 从当前环境继承，未在其中写死）。**若 Redis 设置了密码**，为保证以后单独重启 Tomcat 也能生效，需在 `$TOMCAT_HOME/bin/setenv.sh` 中追加一行持久化：

```bash
export REDIS_PASSWORD='your_redis_password'
```

### 6. 运行期验证、连接测试与常见故障

连接测试（按顺序执行，确认服务端与网络可用后再看应用写入的键）：

```bash
redis-cli -h 127.0.0.1 -p 6379 ping                        # PONG
redis-cli -h 127.0.0.1 -p 6379 -a "$REDIS_PASSWORD" ping   # 启用了 requirepass 时
redis-cli set nfmall:conn:test ok && redis-cli get nfmall:conn:test && redis-cli del nfmall:conn:test
```

应用连接验证（应用启动后执行）：

```bash
tail -f "$TOMCAT_HOME/logs/catalina.out" | grep -iE "Connection refused|NOAUTH|Redis"  # 正常应无报错输出
redis-cli keys 'cart:user:*'                       # 登录后加购，出现购物车 Hash 说明应用已连上 Redis
redis-cli zrange 'mq:order:close:delay' 0 -1       # 下单后出现延迟关单成员
redis-cli info memory | grep used_memory_human     # 查看内存占用
```

若日志持续出现 `Unable to connect to localhost:6379` 或接口返回 503「服务暂不可用，请稍后重试」，按第 2、3、5 步核对 Redis 状态与 `REDIS_*` 注入。

| 现象 | 原因与处理 |
|---|---|
| `RedisConnectionFailureException: Connection refused` | Redis 未启动：`sudo systemctl start redis-server`；或 `REDIS_HOST/PORT` 与 Redis 实际监听不一致 |
| `NOAUTH Authentication required` | Redis 开启了 `requirepass`，但未配置 `REDIS_PASSWORD`；按第 3、5 步补齐并重启 Tomcat |
| 购物车/下单失败、页面报 500，MySQL 正常 | 先 `redis-cli ping`；Redis 不可用时 `OrderCloseTask` 仅告警不刷栈，但购物车与下单接口会失败 |
| `spring.redis.lettuce.pool.*` 不生效 | 确认 `pom.xml` 含 `commons-pool2`（已内置 2.11.1） |

## 目标环境与兼容性对照

依据虚拟机配置截图：**Ubuntu 22.04.1**（Linux 5.15.0-198-generic，amd64）、**OpenJDK 1.8.0_514**（`/usr/lib/jvm/java-8-openjdk-amd64/jre`）、**Apache Maven 3.8.8**（`/opt/apache-maven-3.8.8`）、`en_US` + UTF-8；外置 Tomcat 8.5、MySQL 8、Redis 同机部署。截图未给出内存/CPU，按 2~4GB / 2 核的保守配置处理（虚拟机内用 `free -h`、`nproc` 查看）。

| 环境项 | 项目侧对应 | 兼容性处理 |
|--------|------------|------------|
| JDK 8（javax.*） | Spring Boot 2.7.18（支持 JDK 8 的最后一个 Boot 2.x）、`maven.compiler.source/target=1.8` | 不使用 Jakarta/Java 9+ API；`setenv.sh` 显式指定 JDK 8，避免误用系统高版本 java |
| Tomcat 8.5（Servlet 3.1） | WAR + `SpringBootServletInitializer`，内嵌 Tomcat 设为 `provided` | 内嵌 Tomcat 9（Servlet 4.0）jar 不再进入 `WEB-INF/lib`，消除容器冲突；`java -jar` 仍可用 |
| Maven 3.8.8 | 标准 Maven 工程，无 wrapper/私有插件 | 可在虚拟机直接 `mvn -B clean package -DskipTests` 重编译 |
| UTF-8 / en_US | 源码、SQL、脚本统一 UTF-8 无 BOM；SQL 与 JDBC 使用 utf8mb4 | `-Dfile.encoding=UTF-8`；避免中文乱码 |
| 小内存（按 2~4GB 估计） | Hikari 10 连接、Lettuce 池 8 连接、堆 1GB、G1、关闭 SQL 日志 | 均可通过环境变量覆盖（`JVM_XMX`、连接池在 `application-prod.yml`） |

## 针对该环境的改进点及原因

1. **内嵌 Tomcat 改为 `provided`**：原先 war 的 `WEB-INF/lib` 含 `tomcat-embed-core-9.0.83.jar`，与 Tomcat 8.5 自带的 Servlet 3.1 类重复，易触发 `NoSuchMethodError`/启动失败。改为 provided 后 Boot 将其放入 `WEB-INF/lib-provided`，外置部署与 `java -jar` 两种运行方式都保留。
2. **补齐 `commons-pool2`**：原先 `spring.redis.lettuce.pool.max-active` 等配置在没有 `commons-pool2` 时被静默忽略，小内存虚拟机上 Redis 连接不受控；补依赖后连接池限制真正生效。
3. **Lombok 对齐 Boot 2.7.18 管理版本 1.18.30**：保证用虚拟机 JDK 8u514 重新编译时注解处理稳定。
4. **配置全部环境变量化**：`spring.profiles.active`、`JWT_SECRET`、`DB_*`、`REDIS_*`、`UPLOAD_DIR`、`LOG_DIR` 均可覆盖；`setenv.sh` 统一注入 prod 环境所需变量，不再依赖开发机默认值。
5. **数据库可初始化即用**：`nfmall.sql` 增加 `SET NAMES utf8mb4`、utf8mb4 建库、创建 `nfmall/nfmall123` 应用账号并授权（与 `application-prod.yml` 默认值一致）；JDBC URL 改用 `characterEncoding=UTF-8`，消除中文与连接失败隐患。种子账号 BCrypt 哈希已校验与 `123456` 匹配。
6. **脚本修正与加固**：修复 `upload-and-deploy.ps1` 中 `scp` 目标写成 `cy:@IP` 的拼写错误；`deploy.sh` 自动探测 Tomcat 目录、按 `catalina.base` 精确清理进程、预建上传/日志目录；新增 `vm-setup.sh` 一键预检 + 导入 SQL + 安装 setenv + 部署 + 健康检查。所有 `.sh`/`.sql` 统一 LF 行尾（避免 `/bin/bash^M` 错误）。
7. **定时任务容错**：`OrderCloseTask` 捕获 `DataAccessException`，MySQL/Redis 尚未就绪或临时重启时只告警一次（恢复后自动继续），不再每 10 秒打印异常堆栈、刷爆小磁盘。
8. **规范忽略规则**：`.gitignore` 排除编译产物、IDE 配置、本地凭据与上传目录，仓库不含临时校验脚本与本地路径。

## 虚拟机部署与运行步骤

### 1. 获取源码（宿主机 PowerShell）

```powershell
git clone https://github.com/cy147123/javaee-cd-2026-24110741095-cuiyue.git
cd javaee-cd-2026-24110741095-cuiyue
```

将仓库目录同步到虚拟机（如 `scp -r` 或在虚拟机内 `git clone`），并执行 `chmod +x deploy/*.sh`。

### 2. 一次性前置服务（虚拟机）

```bash
java -version                       # 应为 1.8.0_514
mvn -v                              # 应为 3.8.8（可选，仅源码重编译需要）
sudo apt install -y mysql-server redis-server curl
sudo systemctl enable --now mysql redis-server
# 确认 Tomcat 8.5 目录，例如 $TOMCAT_HOME
ls $TOMCAT_HOME/bin/catalina.sh
```

Redis 的安装、密码、配置项映射与故障排查详见上文「Redis 安装与配置指引」。

### 3. 一键初始化并启动（推荐）

```bash
cd ~/nfmall-project
TOMCAT_HOME=$TOMCAT_HOME APP_PORT=8081 bash deploy/vm-setup.sh
```

该脚本依次完成：环境预检（Java/Maven/OS/内存/CPU）→ 数据库初始化（**仅当 `nf_mall` 无表时导入，避免重复数据**）→ Redis 连通性检查 → 安装 `setenv.sh` 到 Tomcat `bin/` → 备份旧版、部署 war、健康检查。若 MySQL root 设置了密码，用 `DB_ADMIN_USER`/`DB_ADMIN_PASSWORD` 传入；需要重置数据用 `bash deploy/vm-setup.sh --reset`。

### 4. 仅更新 war 的快捷路径

```bash
scp nfmall.war <SSH_USER>@<VM_IP>:/tmp/nfmall.war
ssh <SSH_USER>@<VM_IP> "cd ~/nfmall-project && TOMCAT_HOME=$TOMCAT_HOME APP_PORT=8081 bash deploy/deploy.sh /tmp/nfmall.war"
```

### 5. 在虚拟机上重新编译（可选，需可访问 Maven 仓库或已有 `~/.m2` 缓存）

```bash
export JAVA_HOME=/usr/lib/jvm/java-8-openjdk-amd64
cd ~/nfmall-project && mvn -B clean package -DskipTests
# 产物 target/nfmall.war，再执行第 4 步
```

### 6. 验证与回滚

```bash
curl -fsS http://127.0.0.1:8081/nfmall/index.html        # 返回登录页 HTML 即应用就绪
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1:8081/nfmall/api/categories  # 未登录应返回 401
tail -100 $TOMCAT_HOME/logs/catalina.out
# 回滚：
cp $TOMCAT_HOME/backup/nfmall-<时间戳>.war $TOMCAT_HOME/webapps/nfmall.war
```

浏览器访问 `http://<VM_IP>:8081/nfmall/`，`admin/123456` 进后台、`zhangsan/123456` 逛商城。

> **端口说明**：外置 Tomcat 部署时 `server.port` 无效，端口由 `conf/server.xml` 的 `<Connector port="..."/>` 决定；改端口后同步 `APP_PORT`。
> **常见问题**：接口 500 → 查 MySQL `nfmall` 账号与 Redis；中文乱码 → 确认 SQL 以 utf8mb4 导入且 `setenv.sh` 已安装；图片 404 → 确认 war 内置 `upload/` 与 `/upload/**` 映射；启动报 Servlet 相关错误 → 确认使用的是本工程包生成的 war（内嵌 Tomcat 已 provided）。

## 主要接口

### 前台 /api
| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/auth/register | 注册 |
| POST | /api/auth/login | 登录（返回 JWT） |
| GET  | /api/items | 作品分页（categoryId/keyword/page/size） |
| GET  | /api/items/{id} | 作品详情（Redis 缓存） |
| GET  | /api/categories | 分类列表 |
| GET/POST/PUT/DELETE | /api/cart | 购物车（需登录） |
| POST | /api/orders | 下单（`@Idempotent` 幂等，Redis 预扣库存，可选 `couponCode`：`SHIYI50` 立减 50 元） |
| GET  | /api/orders | 我的订单 |
| POST | /api/orders/{orderNo}/cancel | 取消订单 |
| GET  | /api/orders/{orderNo}/delivery | 查询本人订单物流（未发货为 null） |
| POST | /api/pay/{orderNo} | 模拟支付 |

### 后台 /admin（需 ADMIN 角色）
| 方法 | 路径 | 说明 |
|------|------|------|
| POST/PUT/DELETE | /admin/items | 作品增删改 |
| POST | /admin/items/upload | 图片上传 |
| GET | /admin/orders | 订单分页 |
| POST | /admin/orders/{id}/ship | 发货（可选 `{carrier, trackingNo}`，写入 `delivery_info`） |
| GET | /admin/users | 用户分页 |
| PUT | /admin/users/{id}/status | 启用/禁用用户 |

## 核心设计（亮点）

1. **防超卖**：Redis Lua 脚本原子预扣库存（第一道防线） + 数据库条件更新 `stock >= quantity`（第二道防线），失败时自动回滚 Redis。
2. **分布式锁**：加锁/释放锁均用 Lua 保证原子性，只能释放自己持有的锁。
3. **延迟关单**：下单后发送延迟消息（Redis ZSet 模拟 MQ），15 分钟未支付自动取消并回补双端库存；另有数据库兜底扫描任务。
4. **幂等防重**：`@Idempotent` 注解 + Redis SETNX，防止订单重复提交。
5. **发货与物流**：后台发货在事务内更新订单状态并写入 `delivery_info`（快递公司、运单号、发货/签收状态），前台「我的订单」与 `/api/orders/{orderNo}/delivery` 可查看本人订单物流（对应 FR-10 / UC-06 / TC-D01~D03）。
6. **统一响应/异常**：`Result<T>` + `@RestControllerAdvice` 全局异常（上传超限 400、Redis 不可用 503、参数校验 400、越权 403）。
7. **库存与数据一致性**：Redis 预扣库存键缺失或过期时自动按数据库库存重建（启动时全量同步 + 下单时兜底重试）；下单/取消/改库存后同步失效详情缓存，避免页面与数据库库存不一致。

## 前端界面（内置静态页面）

无需额外部署前端工程，war 包自带页面（纯原生 HTML/CSS/JS，无 CDN 依赖，离线可用）。
视觉规范移植自设计稿「拾遗 SHIYI」：宣纸 / 墨 / 靛青 / 朱砂，宋体标题 + 细线分割 + 印章与回纹装饰。

| 页面 | 地址 | 说明 |
|------|------|------|
| 登录/注册 | `/nfmall/index.html` | 纸感双栏，登录成功写入 JWT 并下发 `NF_TOKEN` HttpOnly Cookie；ADMIN → 控制台，USER → 商城 |
| 商城前台 | `/nfmall/shop.html` | 需登录；首页 / 甄选 / 商品详情 / 购物袋 / 我的订单 / 结算 / 非遗志 / 匠人档案（hash 路由） |
| 管理控制台 | `/nfmall/app.html` | 仅 ADMIN 可访问（USER 访问自动跳回 `shop.html?forbidden=1`）；侧边菜单栏 + 顶部导航栏 + 主内容区 |

> **访问控制规则**：除登录页、登录所需静态资源与行政区划数据（`/css/**`、`/js/**`、`/upload/**`、`/regions/**`）外，所有页面与业务接口均要求先登录——未登录访问页面（`/`、`shop.html`、`app.html` 等）由服务端 302 跳回 `index.html`，访问 `/api/**`、`/admin/**` 返回 HTTP 401 JSON；USER 无法进入 `app.html` 与 `/admin/**`（页面跳回前台、接口返回 HTTP 403 JSON）；ADMIN 可访问前台与后台。页面守卫使用仅限页面请求的 HttpOnly Cookie（`Path=/nfmall`、`SameSite=Lax`），接口仍只认 `Authorization: Bearer`，Cookie 不能用于接口鉴权；前端 `api.js` 另做 token 过期校验与角色兜底重定向。

商城前台的页面与路径：

| hash 路由 | 页面 |
|-----------|------|
| `#/` | 首页（hero、屏风式品类条、本季甄选、非遗志故事带、匠人档案、服务保障） |
| `#/shop?cat=&q=` | 甄选列表（门类/产地/价格筛选、搜索、排序、加载更多） |
| `#/product/:id` | 商品详情（画廊、元信息含库存/销量、规格/包装、数量、非遗档案手风琴、工艺溯源、同类技艺） |
| `#/cart` · `#/checkout` · `#/success` | 购物袋（优惠码 `SHIYI50` 立减 50 元，结算同额抵扣）/ 结算（省/市/区县/乡镇街道/村委会五级联动与内联校验）/ 下单成功 |
| `#/orders` | 我的订单（查看、模拟支付、取消订单；原 `app.html#/orders` 已迁至前台） |
| `#/culture` · `#/craft` | 非遗志 · 匠人档案 |

样式系统文件（`src/main/resources/static/css/`）：

| 文件 | 职责 |
|------|------|
| `shiyi.css` | 设计令牌（色彩/字体/间距/断点）+ 商城组件 |
| `patterns.css` | 非遗视觉层：回纹、印章、题签、卷轴、屏风、册页 |
| `shop.css` / `console.css` / `login.css` | 各入口的少量增补样式 |

- **普通用户**：仅可使用商城前台（含 `#/orders` 我的订单），不能进入管理控制台
- **管理员菜单**：经营概览、作品管理（增删改/上下架）、订单管理（发货）、用户管理（启用/禁用）+ 前台视角入口（商城前台入口打开 `shop.html`）
- 六件种子作品均自带与商品信息相符的实拍风封面（打包在 war 内 `WEB-INF/classes/upload/cover/`，`/upload/**` 磁盘目录优先、classpath 兜底）；后台上传的新封面写入 `UPLOAD_DIR` 磁盘目录后自动生效
- 详情页画廊的「制作现场 / 工坊」为按门类内置的场景图（`upload/scene/`），「细节 · 局部」为每件商品的特写图（`upload/detail/`，按封面文件名自动对应）；任一图片缺失时自动回退为程序化纹样

## 单元测试与代码覆盖率

`src/test/java/com/nfmall/` 共 13 个测试类 69 个用例（控制器、用户/作品/购物车/分类/物流/订单服务、幂等切面、全局异常处理、JWT、关单任务与并发扣减）；其中 `OrderServiceTest` 需本地 MySQL/Redis 已启动，其余 66 个用例使用 Mockito 不依赖外部服务（含 `OrderServiceImplTest` 19 个下单/支付/取消/发货核心路径用例）。

```bash
# 在虚拟机/本机（MySQL 与 Redis 已启动）一次跑完 69 个测试并生成 JaCoCo 报告
DB_USER=nfmall DB_PASSWORD=nfmall123 mvn -B test jacoco:report
# 本机未启动 Redis 时可跳过 OrderServiceTest：mvn -B -Dtest='!OrderServiceTest' test jacoco:report
# 报告入口：target/site/jacoco/index.html（同时生成 jacoco.xml / jacoco.csv）
# 2026-12-30 12:05 虚拟机全量实测：Tests run: 69, Failures: 0, Errors: 0，BUILD SUCCESS（9.653 s）
# JaCoCo 行覆盖率 84.7%（864/1020）、指令 39.7%（4903/12338）、分支 11.0%（184/1672）
# 本机 66 例（不含 OrderServiceTest）单类数据：OrderServiceImpl 行 100.0%（178/178）、分支 98.1%（53/54）
```

## 课程设计过程与交付

| 环节 | 交付位置 / 方式 |
|---|---|
| 需求冻结与迭代 | `docs/需求/需求规格说明书.md`、`用例描述.md`，按平台《需求提升单》逐轮重写 |
| 架构与设计 | `docs/设计/架构设计说明书.md`、`数据库设计说明书.md`、`接口清单.md`、`ADR.md` |
| 测试与安全自查 | `docs/测试/测试用例集.md`、`测试报告.md`（36/36 条全部 PASS，缺陷修复/回归率 11/11 = 100%，单元测试 69 个、虚拟机全量通过、行覆盖率 84.7%）、`安全自查表.md`（SQL 注入/越权/敏感信息/日志，含已知风险与加固计划） |
| 数据库初始化 | `db/nfmall.sql`、`db/reset-data.sql` |
| AI 协作留痕 | `AI_LOG.md` 与本文顶部 AI 工具使用声明 |
| 里程碑与平台闭环 | 仓库标签 `v0.1` / `v0.2` / `v0.3` / `v0.5` / `v1.0`；推送后在平台「版本更新提醒」提交阶段说明，并在「评语历史」逐条回应 |
| 答辩材料 | 答辩 PPT（`docs/答辩/非遗文创电商平台答辩PPT.pptx`）、系统演示脚本（`docs/答辩/系统演示脚本.md`）、答辩前检查清单（`docs/答辩/答辩前检查清单.md`）、平台回复稿（`docs/答辩/平台回复稿.md`）、彩排记录（`docs/答辩/彩排记录-20261230.md`）、AI 使用说明（`docs/答辩/AI使用说明.md`）、工程总结报告（`docs/工程总结报告.md`） |
| 过程台账 | 架构评审记录、中期检查一整改计划、评语整改台账、PR 评审记录（`docs/过程/`；三轮评语回应 32/32、闭环 32/32） |
| 评审留痕 | GitHub PR #1~#8（`docs/pr-review-record`、`docs/defense-checklist`、`docs/ai-log-42`、`docs/doc-index-sync`、`docs/pr-record-fill`、`docs/platform-replies`、`docs/rehearsal-record`、`test/order-service-unit-tests`），记录与合并提交见 `docs/过程/PR评审记录.md` |

版本标签与阶段对应（附注标签，见 `git tag -l -n1`）：

| 标签 | 对应提交 | 阶段说明 |
|---|---|---|
| `v0.1` / `v0.2` | `5dd31c2` | 需求冻结、用例描述与架构/数据库/接口设计文档 |
| `v0.3` | `2252322` | 可运行系统（实现与集成）：前台商城、后台管理、匠人肖像、经营概览可视化 |
| `v0.5` | `6473c88` | 中期整改：全站统一访问控制、全状态测试数据、虚拟机真实测试与 BUG-01~06 回归 |
| `v1.0` | 最新 `main` | 终版：发货物流、第二次评语整改（分层解耦/`assetUrl` 统一/Redis 配置示例）、后台详情跳转前台、收货地区五级联动、详情库存展示、优惠码抵扣与状态校验、弹窗与工具栏样式优化、BUG-07~11 修复、`OrderServiceImpl` 19 个核心路径单元测试，36/36 用例 PASS、缺陷回归率 11/11、69 个单测虚拟机全量通过、行覆盖率 84.7% |

### 分支与提交规范

- 分支策略：`main` 保持可运行交付；阶段性开发与整改在 `dev` / `feature/*` 分支完成并通过合并留痕，标签 `v0.1` / `v0.2` / `v0.3` / `v0.5` / `v1.0` 对应里程碑（附注标签）。
- 提交信息：采用 `feat|fix|docs|style|refactor|test|chore(scope): 描述` 格式，按单一职责拆分小粒度提交（功能、样式、文档、脚本分开提交，避免一次性压缩包导入）。
- 质量约定：每次提交保持可编译；涉及接口/表结构/配置变更时同步更新 `docs/`、`db/` 与 `AI_LOG.md`。
