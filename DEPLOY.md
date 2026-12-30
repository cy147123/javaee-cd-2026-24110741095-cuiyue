# DEPLOY.md — 非遗文创作品展示与电商（NfMall）部署说明

> 适用读者：没有参与本项目开发的同学 / 教师。照抄本文命令即可在**一台全新的 Ubuntu 22.04 虚拟机**上从零完成部署并验证。
> 部署形态：从 GitHub 仓库克隆源码 → 构建 WAR → 部署到 Ubuntu Server 虚拟机中的**外置 Tomcat**运行（脱离 IDEA，非 `java -jar`）。
> 本文所有路径、命令、端口均与仓库中 `pom.xml`、`deploy/*.sh`、`src/main/resources/application-*.yml`、`db/nfmall.sql` 一致。

---

## 1. 环境前提

| 项 | 版本 / 值 | 说明 |
|---|---|---|
| 宿主机 | Windows 10/11 + PowerShell + OpenSSH 客户端 | 用于打包与上传，不需要装 IDEA |
| 目标机 | Ubuntu Server 22.04.1（Linux 5.15，amd64），2~4 GB 内存 / 2 核 | 本例 IP `<VM_IP>`，SSH 用户 `cy` |
| JDK | OpenJDK 1.8.0_514（`/usr/lib/jvm/java-8-openjdk-amd64`） | 项目 `maven.compiler.source/target=1.8` |
| Maven | 3.8.8（`/opt/apache-maven-3.8.8`） | 仅"在虚拟机重编译"时需要；用包内预编译 WAR 可跳过 |
| Servlet 容器 | 外置 Apache Tomcat 8.5（本例 `$TOMCAT_HOME`） | 端口由 `conf/server.xml` 的 `<Connector port="8081"/>` 决定 |
| 数据库 | MySQL 8（`utf8mb4`） | 与 Tomcat 同机 |
| 缓存 | Redis（默认 6379） | 购物车、库存预扣、幂等、延迟关单均依赖它 |
| 应用端口 / 上下文 | `8081` / `/nfmall` | `pom.xml` 的 `<finalName>nfmall</finalName>` 决定上下文路径 |
| 访问地址 | `http://<VM_IP>:8081/nfmall/` | 虚拟机 NAT IP，宿主机与同局域网设备可直接访问 |

> 网络要求：虚拟机的 `8081` 端口对宿主机/局域网可达（VMware NAT 或桥接均可）；云服务器方案还需在安全组放行该端口。
> 端口说明：外置 Tomcat 部署时 `application.yml` 的 `server.port` **不生效**，必须改 `conf/server.xml`，并同步本文与脚本中的 `APP_PORT`。

## 2. 仓库目录

从 GitHub 仓库克隆后目录结构如下：

```
javaee-cd-2026-24110741095-cuiyue/
├── README.md                        # 项目说明与接口清单
├── DEPLOY.md                        # 本部署说明
├── AI_LOG.md                        # AI 协作留痕
├── pom.xml                          # Spring Boot 2.7.18 / JDK 8 / WAR
├── db/                              # 建库 / 建表 / 账号 / 种子数据 / 增量迁移
│   ├── nfmall.sql                   # 全新环境：6 张表（含 delivery_info）+ 6 件种子作品
│   ├── reset-data.sql               # 数据重置：6 分类/3 用户/7 作品/5 订单/2 物流
│   └── add-delivery-info.sql        # 已部署旧库的增量迁移脚本（可重复执行）
├── docs/                            # 需求 / 设计 / 测试文档
├── src/                             # 工程源码与静态资源、内置图片、static/regions 行政区划数据
└── deploy/
    ├── vm-setup.sh                  # 一键初始化（推荐入口，自动探测 war、补增量表）
    ├── deploy.sh                    # 备份 → 停启 Tomcat → 健康检查
    ├── setenv.sh                    # Tomcat 的 JDK8 / JVM / prod 参数
    ├── env.example                  # 配置模板：复制为 deploy/.env 后填写
    ├── load-env.sh                  # 配置加载器：source 后导出全部变量
    ├── verify.sh                    # 部署后 7 组验证（约 11 项），输出 PASS/FAIL
    └── upload-and-deploy.ps1        # Windows 宿主机辅助脚本（需先填顶部 4 个变量）
```

## 3. 在宿主机构建 WAR（可选）

```powershell
cd F:\IDEA\Java EE\javaee-cd-2026-24110741095-cuiyue
mvn -B clean package -DskipTests
# 期望输出：BUILD SUCCESS，产物 target\nfmall.war（约 47 MB，随静态资源略有浮动）
```

`pom.xml` 关键约定：`<packaging>war</packaging>`、`<finalName>nfmall</finalName>`；
`spring-boot-starter-tomcat` 与 `tomcat-embed-el` 均为 `provided`，避免内嵌 Tomcat 9 的 Servlet 4.0 类与外置 Tomcat 8.5 的 Servlet 3.1 类冲突。

## 4. 获取源码

在宿主机 PowerShell 克隆本仓库（或使用 IDEA 的 Git → Clone）：

```powershell
git clone https://github.com/cy147123/javaee-cd-2026-24110741095-cuiyue.git
cd javaee-cd-2026-24110741095-cuiyue
```

将仓库目录同步到虚拟机（如 `scp -r` 或在虚拟机内 `git clone`），并赋予脚本可执行权限：

```bash
chmod +x deploy/*.sh
```

> 仓库不提交 `target/`。`deploy/vm-setup.sh` 会自动查找工程根目录的 `nfmall.war` 或 `target/nfmall.war`；两者都没有时，若虚拟机装有 Maven 会尝试自动 `mvn package`。否则请先在宿主机打包并把 `target/nfmall.war` 上传到虚拟机工程根目录（或直接走第 8 节「仅更新 WAR」的快捷路径）。

## 5. 虚拟机前置服务（一次性）

```bash
java -version                        # 期望 1.8.0_514
mvn -v                               # 期望 3.8.8（仅重编译需要）
sudo apt install -y mysql-server redis-server curl
sudo systemctl enable --now mysql redis-server
ls $TOMCAT_HOME/bin/catalina.sh    # 确认 Tomcat 目录
```

## 6. 数据库初始化

推荐由 `vm-setup.sh` 自动完成；也可手工执行：

```bash
cd ~/nfmall-project
sudo mysql < db/nfmall.sql
mysql -unfmall -pnfmall123 -e "USE nf_mall; SHOW TABLES; SELECT COUNT(*) FROM item;"
```

`nfmall.sql` 会：以 `SET NAMES utf8mb4` 建 `nf_mall` 库；建 `category / item / user / nf_order / order_item / delivery_info` 六张表；
创建应用账号 `nfmall/nfmall123` 并授权；写入 6 个分类、2 个账号（`admin`、`zhangsan`，密码均 `123456`，BCrypt 哈希）与 6 件种子作品；`reset-data.sql` 可重置为 6 分类 / 3 用户 / 7 作品 / 5 种状态订单 / 2 条物流示例。
脚本使用 `CREATE TABLE IF NOT EXISTS`，`vm-setup.sh` 会先查 `information_schema.tables`，**仅在库为空时导入**，避免重复数据；检测到旧库缺少 `delivery_info` 时会自动补执行 `db/add-delivery-info.sql`；需要重置用 `bash deploy/vm-setup.sh --reset`（先补增量表再重置，避免 `TRUNCATE` 失败）。

> 若 MySQL root 设置了密码，用 `DB_ADMIN_USER` / `DB_ADMIN_PASSWORD` 环境变量传入。
> 应用连接串见 `application-prod.yml`：`jdbc:mysql://${DB_HOST:localhost}:${DB_PORT:3306}/nf_mall?useUnicode=true&characterEncoding=UTF-8&serverTimezone=GMT%2B8&useSSL=false&allowPublicKeyRetrieval=true`。

## 7. 运行期配置（setenv.sh）

> **配置外置加固**：此前变量散落在 `setenv.sh`、`vm-setup.sh`、`application-prod.yml` 与本文命令中，他机复现时容易漏配。现统一由 `deploy/env.example` 给出变量清单，`deploy/.env` 保存本机真实值（已被 `.gitignore` 排除，禁止提交），`deploy/load-env.sh` 负责加载并校验模板占位值：

```bash
cp deploy/env.example deploy/.env
vi deploy/.env                       # 至少改 DB_PASSWORD 与 JWT_SECRET
source deploy/load-env.sh            # 导出 TOMCAT_HOME / APP_PORT / DB_* / REDIS_* 等
```

`vm-setup.sh` 会把 `deploy/setenv.sh` 复制到 `$TOMCAT_HOME/bin/setenv.sh` 并 `chmod +x`，由 `catalina.sh` 自动加载。它统一注入：

- `JAVA_HOME=/usr/lib/jvm/java-8-openjdk-amd64`（避免系统默认 Java 11/17 造成字节码不兼容）；
- `CATALINA_OPTS`：堆 `-Xms256m -Xmx${JVM_XMX:-1024m}`、G1、`-Djava.awt.headless=true`、`-Dfile.encoding=UTF-8`、`-Duser.timezone=GMT+8`、`-Dspring.profiles.active=prod`；
- `SPRING_PROFILES_ACTIVE=prod` 与 `DB_USER` / `DB_PASSWORD` / `DB_HOST` / `DB_PORT` / `REDIS_HOST` / `REDIS_PORT`（`REDIS_PASSWORD` 按需注入，见 README「Redis 安装与配置指引」第 3、5 节）；
- `LOG_DIR` / `UPLOAD_DIR` 指向 Tomcat 目录下的绝对路径，避免 `/var/log` 无写权限。

生产环境务必覆盖 `JWT_SECRET`（`application.yml` 中的默认值仅用于开发，不要提交真实密钥）。所有 `.sh` / `.sql` 保持 **LF 行尾**，否则会出现 `/bin/bash^M: bad interpreter`。

## 8. 一键初始化并启动（推荐）

```bash
cd ~/nfmall-project
TOMCAT_HOME=$TOMCAT_HOME APP_PORT=8081 bash deploy/vm-setup.sh
```

脚本依次执行：① 环境预检（war / java / mvn / OS / 内存 / CPU / 探测 Tomcat，找不到 war 时按上文规则查找或编译）→ ② MySQL 初始化（含幂等判断，旧库自动补 `delivery_info`）→ ③ Redis `ping` 检查 → ④ 安装 `setenv.sh` → ⑤ 调用 `deploy.sh` 备份旧版、停 Tomcat、清理旧部署、复制 `nfmall.war` 到 `webapps/`、启动、最长 60 秒健康检查。

仅更新 WAR 的快捷路径（日常迭代推荐，不需要重新初始化数据库）：

```bash
scp target/nfmall.war <SSH_USER>@<VM_IP>:/tmp/nfmall.war
scp deploy/deploy.sh <SSH_USER>@<VM_IP>:/tmp/deploy.sh
ssh <SSH_USER>@<VM_IP> "TOMCAT_HOME=$TOMCAT_HOME APP_PORT=8081 VM_IP=<VM_IP> bash /tmp/deploy.sh /tmp/nfmall.war"
```

（若虚拟机工程目录已同步最新 `deploy/deploy.sh`，也可简化为：
`ssh <SSH_USER>@<VM_IP> "cd ~/nfmall-project && TOMCAT_HOME=$TOMCAT_HOME APP_PORT=8081 bash deploy/deploy.sh /tmp/nfmall.war"`。）

在虚拟机上重新编译（需可访问 Maven 仓库或已有 `~/.m2` 缓存）：

```bash
export JAVA_HOME=/usr/lib/jvm/java-8-openjdk-amd64
cd ~/nfmall-project && mvn -B clean package -DskipTests
# 产物 target/nfmall.war，再执行上面的"仅更新 WAR"路径
```

## 9. 验证访问

> **部署后验证脚本**。`deploy.sh` 原本只做单条 `curl` 健康检查，无法区分「端口不通 / 数据库没导 / Redis 没起 / WAR 没解压」。现提供 `deploy/verify.sh`，按 7 组检查（配置模板与凭据、Tomcat 版本与进程、WAR 与上下文、端口监听、健康检查与访问控制、数据库与缓存、登录页）输出 PASS / FAIL 与退出码，可单条命令覆盖下面 9.1—9.4 的检查；全部通过时常见输出为 `PASS=11 FAIL=0`。

```bash
TOMCAT_HOME=$TOMCAT_HOME APP_PORT=8081 bash deploy/verify.sh
# 期望：=== 汇总：PASS=... FAIL=0 ===  且退出码 0
```

```bash
# 9.1 健康检查（deploy.sh 内部使用同一 URL）：登录页 200 表示应用就绪
curl -fsS http://127.0.0.1:8081/nfmall/index.html

# 9.2 未登录访问控制校验：业务接口应返回 401
curl -s -o /dev/null -w '%{http_code}\n' http://127.0.0.1:8081/nfmall/api/categories
# 登录后携带 Bearer JWT 再查分类/作品：
# curl -fsS -H "Authorization: Bearer <JWT>" "http://127.0.0.1:8081/nfmall/api/items?page=1&size=6"

# 9.3 启动日志
tail -100 $TOMCAT_HOME/logs/catalina.out

# 9.4 Redis 连通性（购物车 / 下单依赖）
redis-cli ping        # 期望 PONG
```

浏览器访问 `http://<VM_IP>:8081/nfmall/`；`admin/123456` 进管理控制台，`zhangsan/123456` 逛商城。
从**另一台电脑或手机**（同一局域网）打开同一地址即可完成非 IDE 访问验证。

核心业务闭环验证顺序：

1. `/nfmall/index.html` 用 `zhangsan / 123456` 登录，页面保存 JWT 并写入 `NF_TOKEN` 页面 Cookie；未登录直接访问 `shop.html` 应被 302 跳回登录页；
2. `/nfmall/shop.html#/shop` 查看作品列表，按分类筛选、搜索；
3. 进入作品详情：首屏参数表可见「库存 / 销量」，画廊展示封面与工序/工坊/细节图；加入购物袋（超过库存会提示「库存不足」）；
4. 打开购物袋，可输入优惠码 `SHIYI50`（立减 50 元，结算页同步抵扣）；点击去结算，填写收货人、手机号，所在地区按「省 / 市 / 区县 / 乡镇街道 / 村委会（社区）」五级选择并填写详细地址后提交订单（`@Idempotent` 防重复提交，Redis Lua 预扣库存 + DB `stock >= quantity` 兜底）；
5. `#/success` 与「我的订单」看到新订单，状态为 `0 待支付`；
6. 调用 `POST /nfmall/api/pay/{orderNo}` 模拟支付，状态变为 `1 已支付`；
7. 用 `admin / 123456` 打开 `/nfmall/app.html#/admin/orders`，对已支付订单点击「发货」，可填写快递公司与运单号（留空默认顺丰并自动生成）；前台「我的订单」与 `GET /nfmall/api/orders/{orderNo}/delivery` 可看到物流信息；
8. 15 分钟未支付的订单由延迟关单队列自动取消并回补库存。

## 10. 常见问题

| 现象 | 原因 | 处理 |
|---|---|---|
| 访问 404 | 上下文路径不是 `/` 或项目名全称 | 固定使用 `/nfmall`（由 WAR 文件名决定） |
| 接口 500 / `Connection refused: localhost/127.0.0.1:6379` | Redis 未启动，购物车、库存预扣、幂等均不可用 | `sudo systemctl start redis-server`；`redis-cli ping` 应返回 `PONG` |
| 详情页显示有库存，结算却提示「库存不足」 | Redis 预扣库存键 `stock:item:{id}` 缺失或过期（Redis 重启丢键 / 数据库重置） | 已修复（BUG-11）：应用启动时与下单预扣失败时都会按数据库库存重建；重启 Tomcat 即可重新同步 |
| 结算页地区下拉加载失败 | 静态数据 `/regions/**` 未随 WAR 部署或被网关拦截 | 确认 `WEB-INF/classes/static/regions/pcas.json` 存在，并检查 `SecurityConfig` 放行 `/js/**`、`/regions/**` |
| `Communications link failure` | MySQL 未启动，或 `DB_*` 账号与 `nfmall.sql` 不一致 | `sudo systemctl start mysql`；核对 `DB_USER/DB_PASSWORD`；确认 `db/nfmall.sql` 已导入 |
| 中文乱码 | SQL 未以 utf8mb4 导入，或 JVM 编码不对 | 确认 `SET NAMES utf8mb4` 与 `-Dfile.encoding=UTF-8` |
| 图片 404 | 上传目录未建立或映射失效 | `mkdir -p $TOMCAT_HOME/upload`，核对 `UPLOAD_DIR`；war 内置 `upload/` 可作兜底 |
| 启动报 Servlet 相关 `NoSuchMethodError` | 用了未把内嵌 Tomcat 设为 `provided` 的 WAR | 使用本工程 `pom.xml` 重新打包，确认 `tomcat-embed-core` 位于 `WEB-INF/lib-provided` |
| `/bin/bash^M: bad interpreter` | 脚本是 CRLF 行尾 | `sed -i 's/\r$//' deploy/*.sh` 或 `dos2unix deploy/*.sh` |
| 端口不通 | `conf/server.xml` 的 Connector 不是 8081，或防火墙/安全组未放行 | 改 Connector 后同步 `APP_PORT` 与访问 URL；云服务器放行安全组 |
| 数据库反复初始化 | 用了 `--reset` 或删了数据卷 | 去掉 `--reset`；`vm-setup.sh` 检测到已有表会跳过导入 |
| 内存不足 / 启动慢 | 小内存虚拟机堆过大 | `JVM_XMX=512m` 覆盖默认 1024m |

## 11. 回滚

`deploy.sh` 每次部署前把旧 WAR 备份到 `$TOMCAT_HOME/backup/nfmall-<时间戳>.war`，只保留最近 5 个：

```bash
cp $TOMCAT_HOME/backup/nfmall-<时间戳>.war \
   $TOMCAT_HOME/webapps/nfmall.war
TOMCAT_HOME=$TOMCAT_HOME APP_PORT=8081 bash deploy/deploy.sh
```

## 12. 命令速查

```bash
# 宿主机（打包并上传 WAR 与部署脚本）
mvn -B clean package -DskipTests
scp target/nfmall.war <SSH_USER>@<VM_IP>:/tmp/nfmall.war
scp deploy/deploy.sh <SSH_USER>@<VM_IP>:/tmp/deploy.sh

# 虚拟机（仅更新 WAR）
ssh <SSH_USER>@<VM_IP> "TOMCAT_HOME=$TOMCAT_HOME APP_PORT=8081 VM_IP=<VM_IP> bash /tmp/deploy.sh /tmp/nfmall.war"

# 虚拟机（首次或完整初始化）
source deploy/load-env.sh
TOMCAT_HOME=$TOMCAT_HOME APP_PORT=8081 bash deploy/vm-setup.sh
TOMCAT_HOME=$TOMCAT_HOME APP_PORT=8081 bash deploy/verify.sh
curl -fsS http://127.0.0.1:8081/nfmall/index.html
tail -100 $TOMCAT_HOME/logs/catalina.out
# 浏览器（任意设备）
# http://<VM_IP>:8081/nfmall/
```

## 13. 课程基线与运行期变量

| 项 | 课程统一基线 | 本工程实测 | 处置 |
|---|---|---|---|
| 命名空间 | Java EE 8 / `javax.servlet.*` 等 | Spring Boot 2.7.18，全仓无 `jakarta.*` | 符合；不因升级建议改包名 |
| Servlet 容器 | Tomcat 9 | 外置 Tomcat 8.5.100（Servlet 3.1） | 如实登记差异；内嵌 Tomcat 依赖为 `provided`，不与容器冲突 |
| 禁止项 | 不得用 Tomcat 10+ / Jakarta EE 9+ | 未使用 | Tomcat 10+ 切换为 `jakarta.*`，与现有代码不兼容，必须拒绝 |

部署前用 `$TOMCAT_HOME/bin/catalina.sh version` 确认主版本；`deploy/verify.sh` 第 2 组会对此自动判定。

本文中的 `<VM_IP>`、`$TOMCAT_HOME`、`${APP_PORT}`、`${DB_PASSWORD}`、`${JWT_SECRET}` 均为占位符，按实际环境替换或由 `deploy/env.example` → `deploy/.env` 注入（`deploy/.env` 被 `.gitignore` 排除，禁止入库）。

部署前置自检：

```bash
ss -lntp | grep ${APP_PORT:-8081}         # 端口是否被占用
bash -n deploy/load-env.sh deploy/verify.sh
source deploy/load-env.sh                  # 无 .env 时告警并沿用默认值
git check-ignore -v deploy/.env             # 确认真实凭据文件不会入库
```
