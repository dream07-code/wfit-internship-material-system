# 第一阶段全量质量与 Docker 验证报告

日期：2026-12-09  
主线版本：经典校务版  
验证分支：`phase1-foundation-material-workflow`

## 结论

经典校务版已作为主交付界面。自动化测试、类型检查、生产构建、依赖审计、Docker Compose 构建、MySQL 初始化、前后端容器启动、四类角色真实登录、文件上传下载和材料提交/审核/退回链路均已验证。

## 测试矩阵

| 范围 | 命令/检查 | 结果 |
| --- | --- | --- |
| 后端单元与集成测试 | `mvnw verify` | 25 个测试通过 |
| 前端类型检查 | `npm run typecheck` | 通过 |
| 前端单元测试 | `npm run test:unit` | 6 个测试通过 |
| 前端 E2E | `npm run test:e2e` | 3 个测试通过 |
| 前端生产构建 | `npm run build` | 通过，已拆分 Vue/Ant Design/Vendor 包 |
| 前端依赖审计 | `npm run audit:release` | 0 个漏洞 |
| Docker Compose 配置 | `docker compose config` | 通过 |
| Docker 镜像构建 | backend + frontend | 通过 |
| MySQL 健康检查 | `mysqladmin ping` | healthy |
| Flyway 初始化 | 数据库检查 | 28 张表，迁移至 v5 |
| 前端与代理 | `/`、`/api/v1/auth/login` | 200，代理登录成功 |
| 后端健康与文档 | `/actuator/health`、OpenAPI、Swagger | UP / 可访问 |
| 四类角色 UI 登录 | student、teacher、college、admin | 全部进入正确工作台 |
| 文件链路 | PDF 上传、下载、SHA-256 比对 | 一致 |
| 材料业务链路 | 新建、提交、教师队列、退回、学生状态 | 全部通过 |

## 发现并修复的问题

Docker + MySQL 全链路冒烟发现学生材料列表在 MySQL 下返回 `50000 internal server error`，而 H2 测试未暴露该问题。

根因：动态拼接数据范围 SQL 时，参数占位符后直接拼接 `ORDER BY`，生成 `?ORDER BY`。H2 可接受，MySQL 8 报语法错误。

处理：

1. 修复 `SubmissionService`、`AuditService`、`BatchService`、`InternshipService`、`UserService` 中动态 SQL 片段的分隔空格。
2. 新增 `SubmissionSqlRegressionTest`，锁定 `? ORDER BY` 的 SQL 拼接结果。
3. 重建 Docker 后端镜像并重新执行真实 MySQL 冒烟，材料列表和提交/审核/退回链路均通过。

## Docker 环境

本次验证使用项目 `wfit-quality-test`，未影响已有容器。

- 前端：`http://127.0.0.1/`
- 后端：`http://127.0.0.1:8080`
- 默认配置使用 MySQL 8.4。
- 本机验证时通过 `MYSQL_IMAGE` 覆盖为已有 MySQL 8.0 镜像，以避免长时间下载；应用已验证兼容 MySQL 8.0。
- 正式部署必须覆盖 `JWT_SECRET`、数据库密码，并使用独立数据卷和备份策略。