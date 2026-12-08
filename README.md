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
