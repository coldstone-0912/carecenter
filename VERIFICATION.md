# 验证记录

本次在 Windows 上使用 JDK 21、Maven 3.9.11、Node.js 24 和 Vite 7 执行验证。

- Maven package 成功，Spring Boot 集成测试通过。测试使用 H2 的 MySQL 模式，覆盖登录、角色权限、输入校验、住户与床位编辑、床位冲突、护理记录和离院。
- Vue 生产构建成功。
- 使用 H2 演示配置启动服务，通过 HTTP 登录并读取运营概览，返回 2 名演示住户、1 名在住住户、2 个床位和 1 条护理记录。
- 当前环境未运行 Docker Compose 或真实 MySQL。上线前需验证 MySQL 建表、事务并发、容器启动与 Nginx 代理，并补充浏览器端端到端测试。
