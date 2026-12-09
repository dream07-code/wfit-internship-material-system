# 潍坊理工学院毕业生实习材料管理系统

前后端分离的实习材料管理系统，覆盖材料提交、多级审核、纸电归档、成绩评定、优秀评选和统计报表。

## 技术栈

- 前端：Vue 3、TypeScript、Vite、Ant Design Vue、Pinia、Axios
- 后端：Java 17、Spring Boot、Spring Security、JWT、MyBatis-Plus、Flyway
- 数据库：MySQL 8
- 部署：Docker Compose、Nginx

## 本地启动

后端：

```powershell
cd backend
./mvnw.cmd test
./mvnw.cmd spring-boot:run
```

前端：

```powershell
cd frontend
npm install
npm run dev
```

Docker Compose 演示环境：

```powershell
docker compose --env-file deploy/.env.example -f deploy/docker-compose.yml up --build

# 可选：覆盖 MySQL 镜像，适合离线或使用已有 MySQL 8 镜像的环境
$env:MYSQL_IMAGE="mysql:8.0"; docker compose --env-file deploy/.env.example -f deploy/docker-compose.yml up --build
```

## 测试

```powershell
cd backend
./mvnw.cmd test

cd ../frontend
npm run typecheck
npm run test:unit
npm run test:e2e
npm run build
npm run audit:release
```

## 项目结构

- `backend/`：Spring Boot 服务端
- `frontend/`：Vue 3 Web 客户端
- `deploy/`：容器编排和部署配置
- `docs/`：设计规格、实施计划、接口和运维文档
- `scripts/`：演示数据和维护脚本

## 演示环境

启动后端时设置 `SPRING_PROFILES_ACTIVE=demo`，系统会自动创建演示账号、演示批次、7 类材料以及一条“退回后重交”的待审核记录。

| 账号 | 角色 | 密码 |
| --- | --- | --- |
| student01 | 实习生 | Demo@123456 |
| teacher01 | 指导教师 | Demo@123456 |
| college01 | 学院管理员 | Demo@123456 |
| admin01 | 学校管理员 | Demo@123456 |

演示路线:

1. 使用 `student01` 登录，进入“我的实习材料”。
2. 新建或编辑材料，上传附件并提交审核。
3. 使用 `teacher01` 登录，在“材料审核”中退回并填写意见。
4. 使用 `student01` 重新登录，查看退回意见并继续修改提交。
5. 使用 `college01` 和 `admin01` 分别体验学院复核与系统管理。

重置演示数据:

```powershell
./scripts/reset-demo.ps1
```

脚本会清理演示业务数据并重建演示角色、组织和批次；重启启用 `demo` 配置的后端后，会自动恢复演示账号和样例提交记录。

## 文档

- 设计规格: `docs/superpowers/specs/2026-12-08-internship-material-system-design.md`
- 第一阶段测试报告: `docs/test/phase-1-test-report.md`
- 部署运维手册: `docs/operations/phase-1-deployment.md`
- OpenAPI 文档: `docs/api/openapi.json`
- 实施计划: `docs/superpowers/plans/2026-12-08-foundation-and-material-workflow.md`

## 本地 H2 演示启动

不依赖 MySQL 时，可使用本地 H2 配置启动后端:

```powershell
cd backend
./mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local,demo" "-Dspring-boot.run.useTestClasspath=true"
```

再启动前端
pm run dev`，访问 `http://localhost:5173`。

## 性能测试

安装 k6 后，在后端 `local,demo` 配置运行:

```powershell
k6 run --env BASE_URL=http://127.0.0.1:8080 tests/performance/material-flow.js
```

脚本默认使用 500 个虚拟用户持续 30 秒，阈值为 P95 ≤ 1500 ms 且错误率 < 1%。
