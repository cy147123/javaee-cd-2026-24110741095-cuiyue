#!/bin/bash
# ============================================================
# NfMall 虚拟机一键初始化（Ubuntu 22.04 / JDK 8 / Maven 3.8.8）
# 用法：在工程包根目录执行  bash deploy/vm-setup.sh
# 可选环境变量：TOMCAT_HOME、APP_PORT、DB_ADMIN_USER、DB_ADMIN_PASSWORD、
#               DB_HOST、DB_PORT、JVM_XMX
# 参数：--reset  在数据库已存在时额外执行 reset-data.sql 重置数据
# ============================================================
set -e

PKG_DIR="$(cd "$(dirname "$0")/.." && pwd)"
SQL_INIT="$PKG_DIR/db/nfmall.sql"
SQL_RESET="$PKG_DIR/db/reset-data.sql"
SQL_DELIVERY="$PKG_DIR/db/add-delivery-info.sql"
WAR=""
if [ -f "$PKG_DIR/nfmall.war" ]; then
    WAR="$PKG_DIR/nfmall.war"
elif [ -f "$PKG_DIR/target/nfmall.war" ]; then
    WAR="$PKG_DIR/target/nfmall.war"
fi

echo "==================== 1. 环境预检 ===================="
command -v java >/dev/null || { echo "[错误] 未找到 java"; exit 1; }
JAVA_LINE="$(java -version 2>&1 | head -1)"
echo "Java  : $JAVA_LINE"
case "$JAVA_LINE" in
    *'1.8'*) ;;
    *) echo "[警告] 当前 java 不是 JDK 8；setenv.sh 会优先使用 /usr/lib/jvm/java-8-openjdk-amd64" ;;
esac
if command -v mvn >/dev/null 2>&1; then
    echo "Maven : $(mvn -v 2>/dev/null | head -1)"
else
    echo "Maven : 未安装（使用已有 war，无需 Maven）"
fi
if [ -z "$WAR" ]; then
    if command -v mvn >/dev/null 2>&1; then
        echo ">>> 未找到 war（根目录或 target/），尝试在虚拟机重新编译..."
        (cd "$PKG_DIR" && mvn -B clean package -DskipTests)
        [ -f "$PKG_DIR/target/nfmall.war" ] && WAR="$PKG_DIR/target/nfmall.war"
    fi
fi
[ -n "$WAR" ] && [ -f "$WAR" ] || {
    echo "[错误] 缺少 war：请先在宿主机执行 mvn -B clean package -DskipTests 并上传 target/nfmall.war，或在虚拟机安装 Maven 后重试"
    exit 1
}
echo "WAR   : $WAR"
echo "OS    : $(uname -srm)  内存: $(free -m | awk '/Mem:/{print $2" MB"}')  CPU: $(nproc) 核"

# Tomcat 探测
if [ -z "$TOMCAT_HOME" ]; then
    for d in "$HOME"/apache-tomcat-* /opt/tomcat* /usr/local/tomcat* /usr/share/tomcat*; do
        if [ -f "$d/bin/catalina.sh" ]; then TOMCAT_HOME="$d"; break; fi
    done
fi
TOMCAT_HOME=${TOMCAT_HOME:-/opt/tomcat8}
echo "Tomcat: $TOMCAT_HOME"
[ -f "$TOMCAT_HOME/bin/catalina.sh" ] || { echo "[错误] 找不到 Tomcat，请设置 TOMCAT_HOME"; exit 1; }

echo "==================== 2. MySQL 初始化 ===================="
DB_ADMIN_USER=${DB_ADMIN_USER:-root}
DB_ADMIN_PASSWORD=${DB_ADMIN_PASSWORD:-}
DB_HOST=${DB_HOST:-127.0.0.1}
DB_PORT=${DB_PORT:-3306}

mysql_exec() {
    if [ -n "$DB_ADMIN_PASSWORD" ]; then
        MYSQL_PWD="$DB_ADMIN_PASSWORD" mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_ADMIN_USER" "$@"
    elif [ "$DB_ADMIN_USER" = "root" ] && sudo -n true 2>/dev/null; then
        sudo -n mysql "$@"          # Ubuntu MySQL 8 默认 root 走 auth_socket
    else
        mysql -h "$DB_HOST" -P "$DB_PORT" -u "$DB_ADMIN_USER" "$@"
    fi
}
command -v mysql >/dev/null || { echo "[错误] 未安装 mysql 客户端"; exit 1; }
TABLES=$(mysql_exec -N -B -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='nf_mall'" 2>/dev/null || echo 0)
if [ "${TABLES:-0}" -eq 0 ]; then
    echo ">>> 导入初始化脚本（建库/建表/账号/种子数据）"
    mysql_exec < "$SQL_INIT"
else
    echo ">>> 检测到已有 ${TABLES} 张表，跳过初始化（避免重复数据）"
    DELIVERY_TABLE=$(mysql_exec -N -B -e "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema='nf_mall' AND table_name='delivery_info'" 2>/dev/null || echo 0)
    if [ "${DELIVERY_TABLE:-0}" -eq 0 ] && [ -f "$SQL_DELIVERY" ]; then
        echo ">>> 旧库缺少 delivery_info 表，执行增量脚本 db/add-delivery-info.sql"
        mysql_exec < "$SQL_DELIVERY"
    fi
    if [ "${1:-}" = "--reset" ]; then
        echo ">>> --reset：重置数据"
        mysql_exec < "$SQL_RESET"
    fi
fi

echo "==================== 3. Redis 检查 ===================="
if command -v redis-cli >/dev/null 2>&1; then
    if [ "$(redis-cli -h "${REDIS_HOST:-127.0.0.1}" -p "${REDIS_PORT:-6379}" ping 2>/dev/null)" = "PONG" ]; then
        echo "Redis : PONG（正常）"
    else
        echo "[警告] Redis 未响应，购物车/下单/幂等将不可用：sudo systemctl start redis-server"
    fi
else
    echo "[警告] 未安装 redis-cli：sudo apt install -y redis-server"
fi

echo "==================== 4. 安装 setenv.sh ===================="
chmod +x "$PKG_DIR/deploy/"*.sh
if [ -f "$TOMCAT_HOME/bin/setenv.sh" ]; then
    cp "$TOMCAT_HOME/bin/setenv.sh" "$TOMCAT_HOME/bin/setenv.sh.bak.$(date +%Y%m%d%H%M%S)"
fi
cp "$PKG_DIR/deploy/setenv.sh" "$TOMCAT_HOME/bin/setenv.sh"
chmod +x "$TOMCAT_HOME/bin/setenv.sh"
mkdir -p "$TOMCAT_HOME/upload" "$TOMCAT_HOME/logs"

echo "==================== 5. 部署并启动 ===================="
TOMCAT_HOME="$TOMCAT_HOME" APP_PORT="${APP_PORT:-8081}" bash "$PKG_DIR/deploy/deploy.sh" "$WAR"

echo "==================== 完成 ===================="
echo "访问：http://<虚拟机IP>:${APP_PORT:-8081}/nfmall/"
echo "账号：admin / 123456（后台）   zhangsan / 123456（商城）"
echo "日志：tail -100 $TOMCAT_HOME/logs/catalina.out"
