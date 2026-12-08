# 第一阶段部署运维手册

## 环境要求

- Java 17 或更高版本
- Node.js 20 或更高版本
- MySQL 8（正式环境）
- Docker 与 Docker Compose（可选，推荐）
- k6（仅性能测试需要）

## 本地开发启动

后端使用 H2 本地配置和演示数据:

```powershell
cd backend
./mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=local,demo" "-Dspring-boot.run.useTestClasspath=true"
```

前端:

```powershell
cd frontend
npm install
npm run dev
```

访问 `http://localhost:5173`。前端开发服务器会将 `/api` 代理到 `http://localhost:8080`。

接口文档:

- Swagger UI: `http://localhost:8080/swagger-ui.html`
- OpenAPI JSON: `http://localhost:8080/v3/api-docs`

## Docker Compose 启动

```powershell
docker compose --env-file deploy/.env.example -f deploy/docker-compose.yml up --build
```

服务:

- MySQL: 3306
- 后端: 8080
- 前端: 80

默认启用 `demo` 配置并挂载 `app-data` 卷保存上传文件。

## 停止服务

```powershell
docker compose --env-file deploy/.env.example -f deploy/docker-compose.yml down
```

保留数据库数据:

```powershell
docker compose --env-file deploy/.env.example -f deploy/docker-compose.yml down
```

如需同时删除数据库卷，再执行 `down -v`。该操作会删除全部数据，执行前必须确认。

## 数据库备份

```powershell
docker compose --env-file deploy/.env.example -f deploy/docker-compose.yml exec -T mysql `
  mysqldump -u internship -pinternship internship > backup.sql
```

恢复:

```powershell
Get-Content backup.sql -Raw | docker compose --env-file deploy/.env.example `
  -f deploy/docker-compose.yml exec -T mysql mysql -u internship -pinternship internship
```

正式环境应使用独立密码、异地备份和定期恢复演练。

## 日志与状态

Docker 环境:

```powershell
docker compose --env-file deploy/.env.example -f deploy/docker-compose.yml logs -f backend
docker compose --env-file deploy/.env.example -f deploy/docker-compose.yml ps
```

健康检查: `http://localhost:8080/actuator/health`

## 演示数据重置

```powershell
./scripts/reset-demo.ps1
```

然后重启启用 `demo` 配置的后端，演示账号和样例提交会自动恢复。

## 常见故障

### 8080 或 5173 端口被占用

停止占用进程，或修改 `SERVER_PORT`、前端 Vite 端口。

### 后端启动提示 JWT 密钥错误

正式环境必须设置至少 32 字节的 `JWT_SECRET`，不要使用 `.env.example` 中的开发值。

### 上传文件失败

检查 `FILE_BASE_DIR` 目录是否存在且可写，确认磁盘空间和 Nginx `client_max_body_size`。

### 数据库迁移失败

确认 MySQL 版本为 8、账号具有建表权限，并检查 `flyway_schema_history`。不要手工修改已应用迁移文件。

### 500 并发压测出现连接失败

检查 Tomcat `max-connections`、数据库连接池、操作系统文件描述符和 Nginx 连接数；生产环境应使用独立压测环境。
