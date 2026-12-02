# 部署指南（DEPLOY）

本文是仓库唯一的部署说明，可从零复现。两种形态任选其一，**按从简到繁排列**：

| 顺序 | 方式 | 适用 | 对外入口 | 依赖 |
| --- | --- | --- | --- | --- |
| 先看 | **方式一（A）Docker Compose** | 最简单，适合第一次部署或快速验证 | `http://<主机>:8082`（容器端口） | Docker 20.10+ / Compose v2 |
| 再看 | **方式二（B）Ubuntu 裸机 + Nginx** | 正式部署（课程验收形态） | `http://127.0.0.1:8080`（VMware NAT 转发） | Ubuntu、JDK 21、Nginx、MySQL 8 |

> 推荐顺序：先用方式一跑通，确认镜像、迁移和接口都正常；需要长期运行或按课程要求部署到虚拟机时，再走方式二。

两种方式共用同一份后端 jar（`chaxu-api-0.1.0.jar`）与同一套 Flyway 迁移（V1–V5），区别只在数据库来源与前端托管方式。

---

## 0. 前置条件

- 代码：`git clone https://github.com/ltcoding410/chaxu_app.git`
- 环境版本：Node.js 20.19+ 或 22.12+、Java 21、Maven 3.6.3+（方式一不需要本机装 Java/Maven，镜像内构建）
- 后端唯一配置是 `backend/src/main/resources/application.yml`，没有 profile；`DB_PASSWORD` 必须通过环境变量提供，缺失会启动失败。

---

## 方式一（A）：Docker Compose（最简单，从零启动）

### A1. 准备环境

安装 Docker Desktop 或 Docker Engine + Compose v2：

```bash
docker --version
docker compose version
```

### A2. 获取代码并配置密码

```bash
git clone https://github.com/ltcoding410/chaxu_app.git
cd chaxu_app
cp backend/.env.example .env
```

编辑根目录 `.env`，至少修改：

```dotenv
DB_PASSWORD=改成你的密码
```

> Compose 会自动读取根目录 `.env`。`backend/.env.example` 只是示例文件，直接改它不会生效。

### A3. 启动

```bash
docker compose up -d --build
```

启动顺序由 `depends_on: condition: service_healthy` 保证：MySQL 健康后才启动 API；API 启动时 Flyway 自动执行 V1–V5 建表与种子数据。

### A4. 验证

```bash
docker compose ps                        # api 应为 healthy
curl -fsS http://127.0.0.1:8082/api/health
bash deploy/verify.sh http://127.0.0.1:8082
```

期望：`docker compose ps` 中 `api` 显示 `healthy`；curl 返回 `{"code":"OK","data":{"status":"UP",...}}`；`verify.sh` 全部 `[PASS]`。

### A5. 常用运维

```bash
docker compose logs -f api      # 跟踪后端日志
docker compose restart api      # 重启
docker compose down             # 停止（保留数据卷 mysql_data）
docker compose down -v          # 停止并删除数据（含数据库）
```

> 注意：Compose 将 MySQL 映射到宿主 `3306`。宿主已有 MySQL 占用时，改 `docker-compose.yml` 中 `mysql.ports` 的宿主端口（如 `13306:3306`），不影响容器内连接。

---

## 方式二（B）：Ubuntu 裸机 + Nginx（正式部署）

适用场景：VMware 里的 Ubuntu 虚拟机，部署后用本机浏览器访问 `http://127.0.0.1:8080`。

| 项 | 值 |
| --- | --- |
| 对外入口 | Nginx 监听虚拟机 8080，宿主机经 VMware NAT 端口转发访问 |
| 后端 | Spring Boot jar，监听 127.0.0.1:8082，由 `/api/` 反向代理 |
| 数据库 | 虚拟机本机 MySQL 8.x，库 `chaxu`，端口 3306 |
| 后端配置 | 只有一份 `application.yml`，无 profile；启动只需 `DB_PASSWORD` |
| 迁移 | 启动时 Flyway 自动执行 V1–V5（表结构、商品、演示店员、门店） |

仓库放在 `~/chaxu`，以下命令都在 Ubuntu 终端执行。

### B1. 准备环境

```bash
sudo apt update
sudo apt install -y openjdk-21-jdk nginx mysql-server git rsync curl
java -version    # 必须是 21
ip addr          # 记下 NAT 网卡地址，如 192.168.80.128
```

安装 Node.js 22（Vite 7 要求 20.19+ 或 22.12+）。

```bash
curl -fsSL https://deb.nodesource.com/setup_22.x | sudo -E bash -
sudo apt install -y nodejs
node -v          # v22.x
```

只有要在虚拟机里打后端 jar 才需要 Maven，否则跳过。

```bash
sudo apt install -y maven
mvn -v
```

### B2. 建库与账号

```bash
sudo systemctl enable --now mysql
sudo mysql <<'SQL'
CREATE DATABASE IF NOT EXISTS chaxu CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'chaxu_app'@'localhost' IDENTIFIED BY '7777';
CREATE USER IF NOT EXISTS 'chaxu_app'@'127.0.0.1' IDENTIFIED BY '7777';
ALTER USER 'chaxu_app'@'localhost' IDENTIFIED BY '7777';
ALTER USER 'chaxu_app'@'127.0.0.1' IDENTIFIED BY '7777';
GRANT ALL PRIVILEGES ON chaxu.* TO 'chaxu_app'@'localhost';
GRANT ALL PRIVILEGES ON chaxu.* TO 'chaxu_app'@'127.0.0.1';
FLUSH PRIVILEGES;
SQL
mysql -h 127.0.0.1 -P 3306 -u chaxu_app -p7777 -e "SELECT 1;"    # 能返回 1 即可
```

两个 host 都要建：JDBC 连 `127.0.0.1` 时 MySQL 可能反解成 `localhost`，只建一个会报 `Access denied`。

### B3. 代码与构建

```bash
git clone https://github.com/ltcoding410/chaxu_app.git ~/chaxu
# 或在宿主机执行：scp -r "d:\ltcoding\奶茶店点单" 用户名@192.168.80.128:~/chaxu
```

构建前端，产物直接落在仓库根 `dist/`（没有 `dist/apps/` 子层），再放到 Nginx 目录。

```bash
cd ~/chaxu
npm ci
npm run build
ls dist/index.html
sudo mkdir -p /var/www/chaxu
sudo rsync -a --delete dist/ /var/www/chaxu/dist/
sudo chown -R www-data:www-data /var/www/chaxu
```

构建后端 jar（输出 `target/chaxu-api-0.1.0.jar`）。

```bash
cd ~/chaxu/backend
mvn -B -DskipTests package
ls target/chaxu-api-0.1.0.jar
```

### B4. 启动后端

先前台跑一次，确认能起来且迁移成功。

```bash
cd ~/chaxu/backend
export DB_PASSWORD='7777'
export SERVER_PORT=8082
java -jar target/chaxu-api-0.1.0.jar
```

日志出现 `Started ChaxuApplication` 后，另开终端验证：

```bash
curl -fsS http://127.0.0.1:8082/api/health
```

返回 `{"code":"OK","data":{"status":"UP",...}}` 即正常。按 `Ctrl+C` 停止，改为后台运行：

```bash
nohup env DB_PASSWORD='7777' SERVER_PORT=8082 \
  java -jar target/chaxu-api-0.1.0.jar > /tmp/chaxu-api.log 2>&1 &
echo $! > /tmp/chaxu-api.pid
```

停止：`kill "$(cat /tmp/chaxu-api.pid)"`。开机自启见 B8。

`DB_URL`、`DB_USERNAME` 有默认值（`127.0.0.1:3306/chaxu`、`chaxu_app`），同机部署可省略；`DB_PASSWORD` 没有默认值，必须提供，且只从环境变量读取，不要写进 `application.yml`。

### B5. 配置 Nginx

```bash
sudo tee /etc/nginx/sites-available/chaxu.conf >/dev/null <<'EOF'
server {
    listen 8080;
    server_name _;
    server_tokens off;

    root /var/www/chaxu/dist;
    index index.html;

    gzip on;
    gzip_min_length 1024;
    gzip_types text/css application/javascript application/json image/svg+xml;

    # 保留 /api 前缀转发：proxy_pass 末尾不能加斜杠
    location /api/ {
        proxy_pass http://127.0.0.1:8082;
        proxy_http_version 1.1;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_read_timeout 30s;
    }

    location /assets/ {
        try_files $uri =404;
        expires 30d;
        add_header Cache-Control "public, immutable";
    }

    # Vue Router history 回退；入口 HTML 不缓存
    location / {
        try_files $uri $uri/ /index.html;
        add_header Cache-Control "no-cache";
    }

    location ~ /\. {
        deny all;
    }
}
EOF
sudo ln -sfn /etc/nginx/sites-available/chaxu.conf /etc/nginx/sites-enabled/chaxu.conf
sudo nginx -t
sudo systemctl enable --now nginx
sudo systemctl reload nginx
sudo ss -ltnp | grep -E ':8080|:8082'
```

默认站点监听 80，不影响 8080。`proxy_pass http://127.0.0.1:8082;` 末尾多一个 `/` 会剥掉 `/api` 前缀，接口会 404。

### B6. 防火墙与端口转发

虚拟机内只放行 8080；8082 与 3306 只供本机使用，不要放行。

```bash
sudo ufw allow 8080/tcp
sudo ufw status
```

宿主机 VMware：虚拟机网络适配器设为 **NAT（VMnet8）**，然后 **编辑 → 虚拟网络编辑器 → 更改设置 → 选中 VMnet8 → NAT 设置 → 端口转发 → 添加**：

| 项 | 填写 |
| --- | --- |
| 主机端口 | `8080` |
| 类型 | `TCP` |
| 主机 IP | 留空或 `192.168.80.1` |
| 虚拟机 IP | B1 中 `ip addr` 看到的地址，如 `192.168.80.128`（不能填 `127.0.0.1`） |
| 虚拟机端口 | `8080` |
| 描述 | `chaxu` |

保存后确认宿主机 VMware NAT Service 在运行。虚拟机 IP 若随 DHCP 变化，转发会失效，建议给网卡配静态 IP。

### B7. 本机验证

宿主机 PowerShell：

```powershell
curl.exe -I http://127.0.0.1:8080
curl.exe -fsS http://127.0.0.1:8080/api/health
bash deploy/verify.sh http://127.0.0.1:8080
```

第一条返回 `HTTP/1.1 200 OK`，第二条返回 `status: UP`。浏览器打开 `http://127.0.0.1:8080`，按顺序走一遍：

1. 首页选择门店（应有 5 家上海门店）→ 进入菜单。
2. 注册或登录 → 加入购物袋 → 下单 → 模拟支付成功，积分增加。
3. 打开 `/orders` 能看到订单，刷新页面不出现 404。
4. 打开 `/staff/login`，用 `staff_demo / Staff123!` 登录，在工作台推进订单状态。

该店员账号由 Flyway V4 创建，仅用于本地验证，上线前删除或停用。真实支付未接入，结算为模拟支付。

### B8. 开机自启（可选）

手工跑通后，用 systemd 常驻。先停掉 B4 的 nohup 进程，避免 8082 冲突。仓库已提供模板 `deploy/chaxu-api.service`，可直接复制后改路径：

```bash
sudo useradd --system --home /opt/chaxu --shell /usr/sbin/nologin chaxu || true
sudo mkdir -p /opt/chaxu /etc/chaxu
sudo cp ~/chaxu/backend/target/chaxu-api-0.1.0.jar /opt/chaxu/
sudo chown -R chaxu:chaxu /opt/chaxu

sudo tee /etc/chaxu/backend.env >/dev/null <<'EOF'
SERVER_PORT=8082
DB_USERNAME=chaxu_app
DB_PASSWORD=7777
EOF
sudo chmod 600 /etc/chaxu/backend.env

sudo tee /etc/systemd/system/chaxu-api.service >/dev/null <<'EOF'
[Unit]
Description=Chaxu Ordering API
After=network.target mysql.service

[Service]
User=chaxu
WorkingDirectory=/opt/chaxu
EnvironmentFile=/etc/chaxu/backend.env
ExecStart=/usr/bin/java -jar /opt/chaxu/chaxu-api-0.1.0.jar
Restart=on-failure
RestartSec=5

[Install]
WantedBy=multi-user.target
EOF
sudo systemctl daemon-reload
sudo systemctl enable --now chaxu-api
sudo systemctl status chaxu-api --no-pager
```

查看日志：`sudo journalctl -u chaxu-api -f`。

### B9. 升级与回滚

```bash
cd ~/chaxu
sudo cp -a /var/www/chaxu/dist /var/www/chaxu/dist.bak
cp backend/target/chaxu-api-0.1.0.jar ~/chaxu-api.jar.bak

git pull
npm ci && npm run build
sudo rsync -a --delete dist/ /var/www/chaxu/dist/
cd backend && mvn -B -DskipTests package

# 用 systemd 时执行（此时已 cd 到 backend）：
#   sudo cp target/chaxu-api-0.1.0.jar /opt/chaxu/ && sudo systemctl restart chaxu-api
# 用 nohup 时按 B4 重跑启动命令
sudo nginx -t && sudo systemctl reload nginx
```

有数据库迁移时先备份 `chaxu` 库；Flyway 只向前执行，不要改动已执行的 V1–V5。回滚即还原 `dist.bak` 与旧 jar 后重启。

---

## 转载与验证脚本

`deploy/verify.sh` 对已部署实例做只读检查（健康检查、商品目录、CSRF）：

```bash
bash deploy/verify.sh http://127.0.0.1:8082     # 方式 A
bash deploy/verify.sh http://127.0.0.1:8080     # 方式 B（经 Nginx）
```

全部输出 `[PASS]` 且退出码为 0 即通过。

---

## 排障

| 现象 | 原因与处理 |
| --- | --- |
| 本机访问超时 | UFW 未放行 8080，或端口转发没保存、虚拟机 IP 已变。先在虚拟机内 `curl 127.0.0.1:8080` 确认服务本身正常 |
| 首页 403 Forbidden | `/var/www/chaxu/dist` 下没有 `index.html` 或权限不对；重新 `rsync` 并 `sudo chown -R www-data:www-data /var/www/chaxu` |
| 首页 404 或目录列表 | `root` 指向层级不对，必须指向包含 `index.html` 的目录 |
| 刷新 `/orders` 404 | Nginx 缺少 `try_files $uri $uri/ /index.html;` |
| `/api/health` 502 | 后端没在 8082 运行；`curl 127.0.0.1:8082/api/health`、`tail -n 50 /tmp/chaxu-api.log` |
| `/api/...` 404、直连后端正常 | `proxy_pass` 末尾多了 `/`，去掉 |
| 启动报 `DB_PASSWORD` 无法解析 | 没设置环境变量；`export DB_PASSWORD='7777'` 后重启 |
| 启动报 `Access denied` | 账号 host 漏建；补建 `localhost` 与 `127.0.0.1`，密码一致 |
| 启动报 Flyway 失败 | 库不存在或账号无权限；先执行 B2，用 `chaxu_app` 登录确认可建表 |
| 门店列表为空 | 迁移未完成（启动日志有 Flyway 报错）；修复后重建空库再启动 |
| 8080 / 8082 被占用 | `sudo ss -ltnp \| grep -E ':8080\|:8082'`，停掉旧进程或旧站点后重启 |
| 登录后仍提示未登录 | 必须从同一个 `http://127.0.0.1:8080` 入口访问；HTTP 下保持 `SESSION_COOKIE_SECURE=false` |

---

## 验证记录

| 日期 | 方式 | 验证人 | 结果 | 说明 |
| --- | --- | --- | --- | --- |
| 2026-12-01 | 本地构建与测试 | 项目成员 | 通过 | `npm run build` 成功；`mvn test` 14 项用例全通过（5 个测试类） |
| 2026-12-01 | 方式 B 后端 + 真实 MySQL（MySQL 8.0） | 项目成员 | 通过 | jar 启动日志显示 Flyway 校验已有迁移并应用 V5；`/api/health` 返回 200；`verify.sh` 6/6 PASS（含 `/api/admin/stats` 未认证返回 401） |
| 2026-12-01 | 方式 A 配置校验 | 项目成员 | 通过 | `docker compose config` 解析正常（服务 `mysql`、`api`）；本机 Docker daemon 未运行，未做镜像构建 |
| 待填 | 方式 A（Docker Compose 从零） | 独立验证人（搭档/教师） | 待验证 | 按 A1–A4 执行，记录 `docker compose ps` 与 `verify.sh` 输出 |
| 待填 | 方式 B（Ubuntu + Nginx + NAT 从零） | 独立验证人（搭档/教师） | 待验证 | 按 B1–B7 执行，记录 `curl -I` 与 `verify.sh` 输出 |

> “独立验证”指由项目成员以外的人按本文从零执行一遍并留下输出；仅有作者自测不算独立验证。
