# 茶序 CHAXU · 奶茶店点单系统

单门店、到店自取的奶茶点单系统：Vue 3 + TypeScript + Pinia 顾客端与门店工作台，Java 21 / Spring Boot 3.5 后端，MySQL 持久化。注册登录、商品目录、下单、积分、优惠券与门店处理均已接入后端；结算为明确标注的模拟支付，不产生真实扣款。

## 核心功能

- **门店选择**：5 家虚拟门店，浏览器定位后由后端用 Haversine 计算距离并按远近排序，无定位时按预设顺序展示。
- **商品与购物袋**：分类、搜索、规格与加料选项，单价由服务端按「规格 + 选项」计算，前端不传可信价格。
- **注册登录**：Spring Security Session 认证，注册仅授予 CUSTOMER，写请求需 CSRF，登录/注册每 IP 20 次/分钟限流。
- **下单与模拟支付**：服务端计价、锁券、生成待支付订单与取餐码；模拟支付成功后写支付记录并发积分。
- **积分与优惠券**：实付每满 1 元得 1 分；积分兑换券、库存与限兑校验、一单一张券、支付成功核销。
- **订单中心**：按状态筛选、取餐码、制作进度与再次点单，刷新路由不 404。
- **门店工作台**：`/admin` 查看门店订单、按顺序推进状态、全局商品上下架、券模板管理与营业汇总，仅 STAFF / ADMIN 可访问。
- **分层后端**：`admin / auth / catalog / ordering / payment / membership / coupon / store / common` 按业务分包，Flyway 管理表结构与种子数据。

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
| `/` | 门店选择：门店列表与距离排序，选定后进入点单 |
| `/menu` | 商品分类、搜索、规格定制、购物袋与模拟结算 |
| `/me` | 顾客个人中心：积分、券、订单与取餐说明 |
| `/member` | 会员权益：积分兑换、券包与积分流水 |
| `/orders` | 订单筛选、取餐码、制作状态与再次点单 |
| `/login` | 顾客与员工共用登录页，注册仅授予顾客角色 |
| `/staff/login` | 店员专属入口 |
| `/admin` | 门店工作台：推进订单、全局商品上下架、券模板管理，需 STAFF / ADMIN |

顾客端不展示工作台入口；门店操作由服务端校验 Session 与角色，前端限制不能替代后端权限。

## 文档

| 文档 | 内容 |
| --- | --- |
| [docs/README.md](docs/README.md) | 文档索引、状态与维护约定 |
| [快速开始](docs/快速开始.md) | 环境要求、启动命令、端口表 |
| [配置说明](docs/配置说明.md) | 环境变量与端口矩阵 |
| [DEPLOY.md](DEPLOY.md) | 部署唯一来源：Docker Compose 与 Ubuntu 裸机 + Nginx 两条从零路径 |
| [数据库与迁移](docs/数据库与迁移.md) | 建库、Flyway V1–V5、备份恢复 |
| [接口与接入说明](docs/接口与接入说明.md) | 接口路径、字段、错误码 |
| [注册登录与本地联调](docs/注册登录与本地联调.md) | 认证实现与联调排障 |
| [测试与验收](docs/测试与验收.md) | 测试命令与验收清单 |
| [实验报告](docs/实验报告/) | 课程实验一至八的 Word 报告（.docx，归档材料） |

[DESIGN.md](DESIGN.md) 记录页面视觉与交互约定，[PRODUCT.md](PRODUCT.md) 记录产品定位。

`docs/实验报告/` 下按实验顺序存放 8 个 `.docx` 文件，命名格式为 `24110741067刘涛 实验N.docx`（N 为一至八）。该目录仅作实验材料归档，不参与项目文档的维护约定。

## 技术栈

| 层 | 技术 |
| --- | --- |
| 前端 | Vue 3.5、TypeScript 5.9、Vite 7、Pinia 3、Vue Router 4、lucide-vue-next |
| 后端 | Java 21、Spring Boot 3.5.6（Web / Validation / Security）、MyBatis-Spring-Boot 3.0.4 |
| 数据库 | MySQL 8.x，Flyway 管理迁移（V1–V5） |
| 测试与构建 | vue-tsc、Maven、JUnit 5 + H2（`MODE=MySQL`） |
| 部署 | Docker Compose（MySQL 8.4 + 多阶段构建镜像）或 Ubuntu 裸机 Nginx + systemd |

## 目录结构

```text
apps/web/src/
  components/     茶杯视觉组件
  pages/          点单、会员、订单、管理端页面
  stores/         Pinia 状态（账号会话、购物袋、会员、订单与门店）
  data/           共享类型与金额格式化
  styles.css      统一设计变量及响应式样式
backend/
  src/main/java/com/chaxu/
    admin/ auth/ catalog/ ordering/ payment/ membership/ coupon/ store/ reporting/ common/
  src/main/resources/db/migration/    Flyway V1–V5
deploy/           verify.sh 验证脚本、chaxu-api.service systemd 模板
docker-compose.yml / backend/Dockerfile
docs/             项目文档（部署见根目录 DEPLOY.md）；实验报告/ 为课程实验 Word 归档
```

前端为单一工程的不同路由，复用状态与设计系统；使用自研轻量组件，未引入 Vant / Element Plus。

## 构建与测试

```powershell
npm run build
cd backend
mvn test
```

前端构建产物为仓库根目录 `dist/`（`index.html` + `assets/`）。后端测试使用 H2 内存库，共 5 个测试类，明细见[测试与验收](docs/测试与验收.md)。

## 部署

完整部署说明见根目录 **[DEPLOY.md](DEPLOY.md)**，提供两条可从零复现的路径：

1. **Docker Compose**：`cp backend/.env.example .env` 后 `docker compose up -d --build`，一键启动 MySQL 8.4 + Spring Boot（`http://127.0.0.1:8082`）。
2. **Ubuntu 裸机 + Nginx**：系统 Nginx 对外 `8080`，`/api/` 反向代理到后端 `127.0.0.1:8082`，JDK 运行 jar，本机 MySQL；含 systemd 开机自启、VMware NAT 端口转发与升级回滚。

两种方式部署完成后都可用 `bash deploy/verify.sh <BASE_URL>` 做一次只读验证。上线前至少完成：删除演示账号、配置 HTTPS 并把 `SESSION_COOKIE_SECURE` 改为 `true`、数据库定时备份。当前结算为模拟支付；退款、超时自动关单、审计与营销后台仍待实现。
