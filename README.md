# 茶序 CHAXU · 奶茶店点单系统

单门店、到店自取的奶茶点单系统：Vue 3 + TypeScript + Pinia 顾客端与门店工作台，Java 21 / Spring Boot 3.5 后端，MySQL 持久化。注册登录、商品目录、下单、积分、优惠券与门店处理均已接入后端；结算为明确标注的模拟支付，不产生真实扣款。

## 快速开始

需要 Node.js 20.19+ 或 22.12+、Java 21、Maven 3.6.3+，以及本机 MySQL 8.x。

```powershell
npm install
npm run dev
```

```powershell
cd backend
$env:DB_PASSWORD = "你的数据库密码"
mvn spring-boot:run
```

后端只有一份 `application.yml`，没有 profile 切换：启动即连接本机 MySQL 并执行 Flyway 迁移。`DB_PASSWORD` 必填，端口默认 `8082`，Vite 把 `/api` 代理到 `http://127.0.0.1:8082`。建库与环境变量见[快速开始](docs/快速开始.md)与[配置说明](docs/配置说明.md)。

演示店员账号 `staff_demo / Staff123!` 由 Flyway V4 在本机 MySQL 初始化，仅用于验证，上线前删除或停用。

## 页面与路由

| 路由 | 说明 |
| --- | --- |
| `/` | 商品分类、搜索、规格定制、购物袋与模拟结算 |
| `/me` | 顾客个人中心：积分、券、订单与取餐说明 |
| `/member` | 会员权益：积分兑换、券包与积分流水 |
| `/orders` | 订单筛选、取餐码、制作状态与再次点单 |
| `/login` | 顾客与员工共用登录页，注册仅授予顾客角色 |
| `/staff/login` | 店员专属入口 |
| `/admin` | 门店工作台：推进订单、商品上下架，需 STAFF / ADMIN |

顾客端不展示工作台入口；门店操作由服务端校验 Session 与角色，前端限制不能替代后端权限。

## 文档

| 文档 | 内容 |
| --- | --- |
| [docs/README.md](docs/README.md) | 文档索引、状态与维护约定 |
| [快速开始](docs/快速开始.md) | 环境要求、启动命令、端口表 |
| [配置说明](docs/配置说明.md) | 环境变量与端口矩阵 |
| [部署指南](docs/部署指南.md) | Ubuntu 裸机 Nginx 8080、VMware NAT 端口转发 |
| [数据库与迁移](docs/数据库与迁移.md) | 建库、Flyway V1–V5、备份恢复 |
| [接口与接入说明](docs/接口与接入说明.md) | 接口路径、字段、错误码 |
| [注册登录与本地联调](docs/注册登录与本地联调.md) | 认证实现与联调排障 |
| [测试与验收](docs/测试与验收.md) | 测试命令与验收清单 |

[DESIGN.md](DESIGN.md) 记录页面视觉与交互约定，[PRODUCT.md](PRODUCT.md) 记录产品定位。

## 技术栈与目录

```text
apps/web/src/
  components/     茶杯视觉组件
  pages/          点单、会员、订单、管理端页面
  stores/         购物袋、会员、订单与门店状态
  data/           共享类型与金额格式化
  styles.css      统一设计变量及响应式样式
backend/
  src/main/java/com/chaxu/
    admin/ auth/ catalog/ ordering/ payment/ membership/ coupon/ store/ reporting/ common/
  src/main/resources/db/migration/    Flyway V1–V5
docs/             项目文档
```

前端为单一工程的不同路由，复用状态与设计系统；使用自研轻量组件，未引入 Vant / Element Plus。

## 构建与测试

```powershell
npm run build
cd backend
mvn test
```

前端构建产物为仓库根目录 `dist/`（`index.html` + `assets/`）。后端测试使用 H2 内存库，共 4 个测试类，明细见[测试与验收](docs/测试与验收.md)。

## 部署

生产采用 **Ubuntu 裸机**：系统 Nginx 对外 `8080`，`/api/` 反向代理到后端 `127.0.0.1:8082`，JDK 运行 jar，本机 MySQL。完整站点配置、systemd、验证与回滚见[部署指南](docs/部署指南.md)。

本地虚拟机验证用 VMware NAT + 端口转发（VMnet8，宿主 8080 → 虚拟机 8080），本机通过 `http://127.0.0.1:8080` 访问，步骤同样在部署指南中。

> 仓库同时提供 Docker/Compose 方案：根目录 `docker-compose.yml` 一键启动 MySQL 8 + Spring Boot 3.5.6（实验七新增），`backend/Dockerfile` 多阶段构建（`eclipse-temurin:21-jre-alpine`，含 HEALTHCHECK），`deploy/verify.sh` 部署验证脚本，`deploy/chaxu-api.service` systemd 开机自启模板。

上线前至少完成：删除演示账号、配置 HTTPS 并把 `SESSION_COOKIE_SECURE` 改为 `true`、数据库定时备份。当前结算为模拟支付；退款、超时自动关单、审计与营销后台仍待实现。
