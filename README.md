# 潍坊理工学院毕业生实习材料管理系统

前后端分离的实习材料管理系统，覆盖材料提交、多级审核、纸电归档、成绩评定、优秀评选和统计报表。

## 技术栈

- 前端：Vue 3、TypeScript、Vite、Element Plus、Pinia、Axios、ECharts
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
```

## 测试

```powershell
cd backend
./mvnw.cmd test

cd ../frontend
npm run test:unit
npm run test:e2e
```

## 项目结构

- `backend/`：Spring Boot 服务端
- `frontend/`：Vue 3 Web 客户端
- `deploy/`：容器编排和部署配置
- `docs/`：设计规格、实施计划、接口和运维文档
- `scripts/`：演示数据和维护脚本
