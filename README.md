# 颐护运营管理系统

基于原养老院项目的个人实践版本。使用 Java 21、Spring Boot 3、Spring JDBC、MySQL 8、Vue 3 和 Vite，实现住户、床位、入住离院与护理记录流程。

## Windows 本地演示

无需 Docker 或 MySQL。安装 JDK 21、Maven、Node.js 22.13 以上及 pnpm 11 后，在项目根目录执行：

```powershell
Set-Location frontend
pnpm install --frozen-lockfile
Set-Location ..
powershell -NoProfile -ExecutionPolicy Bypass -File .\run-local-demo.ps1
```

访问 http://localhost:5173 。管理员为 `admin`，密码为 `local-admin-password`。护理员为 `nurse`，密码为 `local-nurse-password`。按 Ctrl+C 停止。演示使用 H2 内存数据库，重启后数据重置。日志位于 .local-demo。当前工作区已有依赖时可直接运行脚本。

## 快速演示

安装 Docker 和 Docker Compose，在项目根目录执行：

```sh
cp .env.example .env
docker compose up --build
```

打开 http://localhost:8088 。Windows PowerShell 可用 `Copy-Item .env.example .env`。演示账号为 `admin` 和 `nurse`，密码分别取自 .env 的 CARE_ADMIN_PASSWORD 与 CARE_NURSE_PASSWORD。首次启动 demo 配置会写入虚构住户和床位。数据库通过命名卷持久化。停止服务使用 `docker compose down`，保留数据。

## 本地开发

需要 JDK 21、Maven 3.9、Node.js 22.13 以上、pnpm 11 和 MySQL 8。先创建空数据库 carecenter 和仅有该库权限的用户。以环境变量配置 DB_URL、DB_USER、DB_PASSWORD、CARE_ADMIN_PASSWORD、CARE_NURSE_PASSWORD。两个账号密码至少 10 个字符。

```sh
# Linux/macOS 示例，Windows 使用 $env:变量名 设置
export DB_URL='jdbc:mysql://localhost:3306/carecenter?serverTimezone=UTC'
export DB_USER=carecenter
export DB_PASSWORD='your-db-password'
export CARE_ADMIN_PASSWORD='your-admin-password'
export CARE_NURSE_PASSWORD='your-nurse-password'
export SPRING_PROFILES_ACTIVE=demo
mvn spring-boot:run
```

另开终端进入 frontend，执行 `corepack enable`、`corepack prepare pnpm@11.25.0 --activate`、`pnpm install --frozen-lockfile`、`pnpm dev`。Vite 将 /api 代理至 8080。后端测试执行 `mvn test`，前端构建执行 `pnpm build`。

## 业务流程

1. 管理员建立住户档案和床位。
2. 选择待入住或已离院住户及空闲床位办理入住。
3. 护理人员或管理员为在住住户添加护理记录。
4. 管理员办理离院，系统释放床位并保留历史记录。

入住和离院在事务内锁定住户与床位。活动入住的住户和床位分别受唯一约束保护。写操作同时记录操作人、动作和目标编号。接口对输入做校验，冲突返回 409。登录返回有效期一小时的随机令牌，前端仅在内存中保存。

## 接口

| 方法 | 路径 | 权限 |
| --- | --- | --- |
| POST | /api/login | 公开 |
| POST | /api/logout | 登录 |
| GET | /api/me、/api/summary | 登录 |
| GET / POST | /api/residents | 登录 / 管理员 |
| PUT | /api/residents/{id} | 管理员 |
| GET / POST | /api/beds | 登录 / 管理员 |
| PUT | /api/beds/{id} | 管理员 |
| GET / POST | /api/stays | 登录 / 管理员 |
| POST | /api/stays/{id}/discharge | 管理员 |
| GET / POST | /api/records | 登录 |

受保护接口使用 Authorization: Bearer <token>。住户列表支持 offset 和 limit，单页最多 100 条。入住与护理记录列表展示最近 200 条。

## 数据与安全边界

原始实体、Mapper 和建表脚本保存在 legacy，仅供参考。新系统使用 cc_ 前缀表，不会自动迁移旧数据。迁移前需制定字段映射、备份和校验方案。schema.sql 用于空库初始化，正式环境应引入版本化迁移。

此版本适合面试演示。账号由环境变量配置，令牌存于单实例内存，重启后失效。未实现统一身份认证、细粒度护理分组、持久化会话、完整审计查询或生产级限流。真实养老数据涉及隐私，部署前需补齐 HTTPS、密钥管理、权限审查、日志脱敏、备份恢复与安全测试。不要将演示密码用于共享环境。
