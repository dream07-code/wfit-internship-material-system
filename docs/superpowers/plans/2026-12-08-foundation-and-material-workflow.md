# 基础平台与实习材料工作流 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 交付一个可运行、可测试的系统基础平台，并完成学生、指导教师和学院管理员参与的实习材料提交、多级审核、退回重交和版本留痕闭环。

**Architecture:** 使用 Vue 3 单页前端、Spring Boot 模块化单体后端和 MySQL 8。后端先建立统一认证、RBAC、组织、实习批次和材料领域模块；前端按角色提供登录、材料提交和审核工作台。文件保存通过统一存储接口隔离，首期使用本地磁盘实现。

**Tech Stack:** Java 17、Spring Boot 3.3.x、Spring Security、JWT、MyBatis-Plus 3.5.x、Flyway、Testcontainers MySQL、Apache POI 5.x、MySQL 8、SpringDoc OpenAPI、Vue 3、TypeScript、Vite、Element Plus、Pinia、Axios、Vitest、Playwright、Docker Compose。

**Spec:** `D:/develop/zsq/docs/superpowers/specs/2026-12-08-internship-material-system-design.md`

## Plan Series

完整规格按可独立验收的纵向子系统拆分为四份实施计划:

1. 本计划: 基础平台、认证权限、材料提交、多级审核、版本留痕和演示环境。
2. 纸质核对与归档计划: 纸电核对、档案编号、Word 预览、批量 ZIP、报表导出基础。
3. 成绩与评优计划: 成绩规则、录入发布、优秀实习生、优秀指导教师、公示与异议。
4. 报表与生产交付计划: 数据看板、XLSX 报表、消息催办、备份、监控、安全加固、性能和完整交付文档。

本计划完成后形成可运行系统，但不包含后续计划中的归档、成绩、评优、看板和生产硬化能力。

## Global Constraints

- 前后端分离；后端接口统一使用 `/api/v1` 前缀。
- 统一响应体为 `code`、`message`、`data`，成功时 `code=0`。
- 仅实现账号密码登录，不接入统一身份认证或教务系统。
- 所有业务接口必须执行认证、功能权限和数据归属三层校验。
- 学生只能访问本人数据，指导教师只能访问本人指导学生，学院管理员只能访问本学院数据。
- 材料状态转换必须由后端状态机校验，前端状态仅用于展示。
- 文件必须使用 UUID 重命名并保存原始文件名；禁止可执行脚本文件。
- 每次材料重新提交必须保留旧版本内容和附件快照。
- 分数和权重字段使用 `BigDecimal`。
- 列表接口必须分页；批量接口必须逐条鉴权并使用事务。
- 所有关键写操作必须记录审计日志。
- 测试环境初始化数据与生产初始化脚本分离。
- 后端测试命令为 `./mvnw test`；前端单元测试命令为 `npm run test:unit`；端到端测试命令为 `npm run test:e2e`。

## Review Focus

1. **跨用户或跨学院越权访问:** 学生 A 修改请求参数访问学生 B 时必须返回 `40300`；由 Task 3 和 Task 6 的集成测试覆盖。
2. **材料并发审核和非法状态转换:** 旧版本审核请求、草稿直接通过、已归档材料再次提交时必须返回 `40900`；由 Task 5 和 Task 7 的测试覆盖。
3. **伪装或危险文件上传:** 扩展名与文件签名不一致、MIME 不匹配或上传 `.exe` 时必须拒绝且不落库；由 Task 6 的上传安全测试覆盖。
4. **退回重交后历史丢失:** 新版本提交后旧内容、旧附件和审核意见仍可查询，且历史版本不可修改；由 Task 6 和 Task 7 的版本测试覆盖。
5. **批量审核部分失败:** 批量请求中存在越权或状态冲突记录时，整批不得部分提交，响应必须指出失败记录；由 Task 7 的事务测试覆盖。

---

## File Structure

- `backend/`: Spring Boot 应用、数据库迁移、单元测试和集成测试。
- `frontend/`: Vue 3 应用、角色页面、组件、状态、API 客户端和前端测试。
- `deploy/docker-compose.yml`: MySQL、后端、前端和 Nginx 的演示编排。
- `scripts/seed-demo.sql`: 仅用于演示环境的完整角色和业务测试数据。
- `README.md`: 环境要求、启动方式、演示账号和测试命令。
- `docs/api/openapi.json`: Task 10 从运行中的后端导出的接口文档。

---

## Task 1: Monorepo and Toolchain

**Files:**
- Create: `README.md`
- Create: `backend/pom.xml`
- Create: `backend/mvnw`, `backend/mvnw.cmd`, `backend/.mvn/wrapper/maven-wrapper.properties`
- Create: `backend/src/main/java/cn/wfit/internship/InternshipApplication.java`
- Create: `backend/src/test/java/cn/wfit/internship/InternshipApplicationTest.java`
- Create: `frontend/package.json`, `frontend/package-lock.json`
- Create: `frontend/vite.config.ts`, `frontend/tsconfig.json`, `frontend/src/main.ts`, `frontend/src/App.vue`
- Create: `frontend/tests/unit/app.spec.ts`
- Create: `deploy/docker-compose.yml`, `deploy/.env.example`
- Create: `.gitignore`, `.editorconfig`

**Interfaces:**
- Produces: 后端启动类 `cn.wfit.internship.InternshipApplication`。
- Produces: 前端开发入口 `/` 和脚本 `dev`、`build`、`test:unit`、`test:e2e`。
- Produces: `GET /actuator/health` 返回 `UP`。

- [ ] **Step 1: 写后端启动和健康检查失败测试**

测试文件: `backend/src/test/java/cn/wfit/internship/InternshipApplicationTest.java`
测试名称: `contextLoadsAndHealthIsUp`
断言: Spring 上下文加载成功；MockMvc 访问 `/actuator/health` 返回 HTTP 200，响应 JSON 的 `status` 为 `UP`。

- [ ] **Step 2: 写前端最小渲染失败测试**

测试文件: `frontend/tests/unit/app.spec.ts`
测试名称: `appShowsSystemName`
断言: 挂载 `App.vue` 后页面包含文本 `毕业生实习材料管理系统`。

- [ ] **Step 3: 运行两个失败测试**

Run: `./mvnw test` 和 `npm run test:unit`
Expected: 两个测试均因应用或组件不存在而失败。

- [ ] **Step 4: 创建项目骨架和运行配置**

后端使用 `spring-boot-starter-web`、`spring-boot-starter-actuator` 和 Java 17；前端使用 Vue 3、TypeScript 和 Vite。`deploy/docker-compose.yml` 预留 `mysql`、`backend`、`frontend` 服务并读取 `.env`。

- [ ] **Step 5: 运行测试验证通过**

Run: `./mvnw test`、`npm run test:unit`、`npm run build`
Expected: 测试 PASS，前端构建成功。

- [ ] **Step 6: Commit**

```bash
git add README.md backend frontend deploy .gitignore .editorconfig
git commit -m "chore: scaffold internship system"
```

---

## Task 2: Database and Common API Foundation

**Files:**
- Create: `backend/src/main/resources/db/migration/V1__system.sql`
- Create: `backend/src/main/resources/db/migration/V2__internship_material.sql`
- Create: `backend/src/main/java/cn/wfit/internship/common/api/ApiResponse.java`
- Create: `backend/src/main/java/cn/wfit/internship/common/api/PageResponse.java`
- Create: `backend/src/main/java/cn/wfit/internship/common/exception/AppException.java`
- Create: `backend/src/main/java/cn/wfit/internship/common/exception/GlobalExceptionHandler.java`
- Create: `backend/src/test/java/cn/wfit/internship/common/GlobalExceptionHandlerTest.java`
- Test: `backend/src/test/resources/schema-smoke.sql`

**Interfaces:**
- Produces: `ApiResponse<T>` 的 `code`、`message`、`data` 字段。
- Produces: `PageResponse<T>` 的 `items`、`total`、`page`、`pageSize` 字段。
- Produces: 错误码常量 `40000`、`40100`、`40300`、`40400`、`40900`、`42200`、`50000`。
- Produces: Flyway 迁移创建用户、角色、权限、组织、批次、材料配置、提交、版本、文件和审计日志表。

- [ ] **Step 1: 写数据库结构冒烟失败测试**

测试名称: `coreTablesExist`
断言: Flyway 执行后存在 `sys_user`、`sys_role`、`sys_dept`、`intern_batch`、`material_type_config`、`material_submission`、`material_version`、`material_file`、`material_audit_log`，并包含 `id`、`create_time`、`update_time`、`is_deleted` 公共字段。

- [ ] **Step 2: 写异常响应失败测试**

测试名称: `appExceptionUsesDocumentedEnvelope`
断言: 抛出 `AppException(42200, "business rule failed")` 时响应为 `code=42200`、`message=business rule failed`、`data=null`。

- [ ] **Step 3: 运行失败测试**

Run: `./mvnw test`
Expected: 表结构和异常处理测试失败。

- [ ] **Step 4: 实现 Flyway、实体基类和统一响应**

所有业务表使用逻辑删除和 `version` 乐观锁字段；唯一索引至少覆盖登录名、材料提交业务键、归档编号和介绍信编号。

- [ ] **Step 5: 运行测试验证通过**

Run: `./mvnw test`
Expected: PASS。

- [ ] **Step 6: Commit**

```bash
git add backend/src/main backend/src/test backend/src/main/resources/db
git commit -m "feat: add database and common api foundation"
```

---

## Task 3: Authentication and RBAC

**Files:**
- Create: `backend/src/main/java/cn/wfit/internship/auth/AuthController.java`
- Create: `backend/src/main/java/cn/wfit/internship/auth/AuthService.java`
- Create: `backend/src/main/java/cn/wfit/internship/auth/JwtService.java`
- Create: `backend/src/main/java/cn/wfit/internship/auth/SecurityConfig.java`
- Create: `backend/src/main/java/cn/wfit/internship/auth/dto/LoginRequest.java`
- Create: `backend/src/main/java/cn/wfit/internship/auth/dto/LoginResponse.java`
- Create: `backend/src/main/java/cn/wfit/internship/auth/dto/UserProfileResponse.java`
- Test: `backend/src/test/java/cn/wfit/internship/auth/AuthIntegrationTest.java`
- Test: `backend/src/test/java/cn/wfit/internship/auth/DataScopeIntegrationTest.java`

**Interfaces:**
- Consumes: `ApiResponse<T>`、用户和角色表。
- Produces: `POST /api/v1/auth/login`，请求 `{username,password}`，返回 `{accessToken,refreshToken,expiresIn,user}`。
- Produces: `GET /api/v1/auth/me` 返回 `UserProfileResponse`。
- Produces: `SecurityContext` 中的 `CurrentUser(id, username, primaryRole, deptId, managedDeptId)`。
- Produces: `@PreAuthorize` 权限标识 `user:read`、`user:create`、`batch:manage`、`material-type:manage`、`material:submit`、`material:audit`、`material:college-audit`。

- [ ] **Step 1: 写认证失败测试**

测试名称: `loginRejectsWrongPassword`
断言: 错误密码返回 `40100`；连续失败后账号按配置锁定；响应不包含密码散列或 Token 明文。

- [ ] **Step 2: 写数据范围失败测试**

测试名称: `horizontalAccessIsForbidden`
断言: 学生 A 使用有效 Token 请求学生 B 的材料详情时返回 `40300`；教师请求非本人指导学生返回 `40300`；学院管理员请求其他学院返回 `40300`。

- [ ] **Step 3: 运行失败测试**

Run: `./mvnw test`
Expected: 认证和数据范围测试失败。

- [ ] **Step 4: 实现 JWT、Spring Security 和当前用户服务**

密码使用 BCrypt；Access Token 默认 30 分钟，Refresh Token 默认 7 天；生产密钥从环境变量读取，不在仓库保存。

- [ ] **Step 5: 运行测试验证通过**

Run: `./mvnw test`
Expected: PASS。

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/cn/wfit/internship/auth backend/src/test/java/cn/wfit/internship/auth
git commit -m "feat: add jwt auth and rbac"
```

---

## Task 4: Organization, Users and Internship Batches

**Files:**
- Create: `backend/src/main/java/cn/wfit/internship/system/UserController.java`
- Create: `backend/src/main/java/cn/wfit/internship/system/DeptController.java`
- Create: `backend/src/main/java/cn/wfit/internship/system/UserService.java`
- Create: `backend/src/main/java/cn/wfit/internship/system/DeptService.java`
- Create: `backend/src/main/java/cn/wfit/internship/internship/BatchController.java`
- Create: `backend/src/main/java/cn/wfit/internship/internship/BatchService.java`
- Create: `backend/src/main/java/cn/wfit/internship/internship/StudentInternshipController.java`
- Test: `backend/src/test/java/cn/wfit/internship/system/OrganizationIntegrationTest.java`
- Test: `backend/src/test/java/cn/wfit/internship/internship/BatchIntegrationTest.java`

**Interfaces:**
- Consumes: `CurrentUser`、`PageResponse<T>`、Flyway 的组织和批次表。
- Produces: `GET/POST/PUT /api/v1/users`、`GET/POST/PUT /api/v1/depts`、`GET/POST/PUT /api/v1/batches`。
- Produces: `POST /api/v1/users/import`，接收用户导入任务并返回逐行成功或错误结果。
- Produces: `GET /api/v1/internships` 和 `PUT /api/v1/internships/{id}`。

- [ ] **Step 1: 写用户管理失败测试**

测试名称: `adminCanCreateUserAndStudentCannot`
断言: 学校管理员可创建用户；学生调用创建接口返回 `40300`；重复登录名返回 `40900`。

- [ ] **Step 2: 写批次时间窗口失败测试**

测试名称: `batchRejectsInvalidWindow`
断言: 截止时间早于开放时间时返回 `42200`；已关闭批次不能创建材料配置；学院管理员只能管理本学院批次范围。

- [ ] **Step 3: 运行失败测试**

Run: `./mvnw test`
Expected: 用户和批次测试失败。

- [ ] **Step 4: 实现组织树、用户和实习批次服务**

用户导入解析 CSV 或 XLSX，逐行验证登录名、手机号、组织和角色；批次规则使用 JSON 保存并提供校验服务。

- [ ] **Step 5: 运行测试验证通过**

Run: `./mvnw test`
Expected: PASS。

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/cn/wfit/internship/system backend/src/main/java/cn/wfit/internship/internship backend/src/test
git commit -m "feat: add organization users and internship batches"
```

---

## Task 5: Material Configuration and State Machine

**Files:**
- Create: `backend/src/main/java/cn/wfit/internship/material/MaterialTypeController.java`
- Create: `backend/src/main/java/cn/wfit/internship/material/MaterialTypeService.java`
- Create: `backend/src/main/java/cn/wfit/internship/material/SubmissionState.java`
- Create: `backend/src/main/java/cn/wfit/internship/material/SubmissionStateMachine.java`
- Create: `backend/src/main/java/cn/wfit/internship/material/dto/MaterialTypeConfigDto.java`
- Test: `backend/src/test/java/cn/wfit/internship/material/SubmissionStateMachineTest.java`
- Test: `backend/src/test/java/cn/wfit/internship/material/MaterialTypeIntegrationTest.java`

**Interfaces:**
- Consumes: `CurrentUser`、批次表和 `material_type_config`。
- Produces: 枚举 `DRAFT`、`PENDING_TEACHER`、`RETURNED_BY_TEACHER`、`PENDING_COLLEGE`、`RETURNED_BY_COLLEGE`、`PENDING_PAPER_CHECK`、`PAPER_MISMATCH`、`ARCHIVED`。
- Produces: `SubmissionStateMachine.canTransition(SubmissionState from, SubmissionState to, MaterialTypeConfigDto config): boolean`。
- Produces: `GET/POST/PUT /api/v1/material-types`。

- [ ] **Step 1: 写状态机失败测试**

测试名称: `onlyDocumentedTransitionsAreAllowed`
断言: 所有合法转换返回 `true`；`DRAFT -> ARCHIVED`、`PENDING_TEACHER -> ARCHIVED` 中需要复核的配置、`ARCHIVED -> PENDING_TEACHER` 返回 `false`；不同配置是否直达归档由 `requireCollegeReview` 和 `requirePaperCheck` 决定。

- [ ] **Step 2: 写材料配置失败测试**

测试名称: `schoolAdminCanConfigureSevenMaterialTypes`
断言: 初始化后存在 7 个材料编码；重复编码返回 `40900`；非法 JSON 规则返回 `42200`；学生不能修改配置。

- [ ] **Step 3: 运行失败测试**

Run: `./mvnw test`
Expected: 状态机和配置测试失败。

- [ ] **Step 4: 实现状态机和配置服务**

状态转换在服务层执行；配置修改保存版本号，不影响已创建提交记录保存的规则快照。

- [ ] **Step 5: 运行测试验证通过**

Run: `./mvnw test`
Expected: PASS。

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/cn/wfit/internship/material backend/src/test/java/cn/wfit/internship/material
git commit -m "feat: add material config and state machine"
```

---

## Task 6: File Storage, Submissions and Versions

**Files:**
- Create: `backend/src/main/java/cn/wfit/internship/file/FileStorage.java`
- Create: `backend/src/main/java/cn/wfit/internship/file/LocalFileStorage.java`
- Create: `backend/src/main/java/cn/wfit/internship/file/FileValidationService.java`
- Create: `backend/src/main/java/cn/wfit/internship/file/FileController.java`
- Create: `backend/src/main/java/cn/wfit/internship/material/SubmissionController.java`
- Create: `backend/src/main/java/cn/wfit/internship/material/SubmissionService.java`
- Create: `backend/src/main/java/cn/wfit/internship/material/VersionService.java`
- Test: `backend/src/test/java/cn/wfit/internship/file/FileUploadSecurityIntegrationTest.java`
- Test: `backend/src/test/java/cn/wfit/internship/material/SubmissionVersionIntegrationTest.java`

**Interfaces:**
- Consumes: `SubmissionStateMachine`、`MaterialTypeConfigDto`、`CurrentUser`。
- Produces: `POST /api/v1/files` 返回 `{fileId,fileName,size,sha256}`。
- Produces: `POST /api/v1/submissions` 创建草稿。
- Produces: `PUT /api/v1/submissions/{id}/draft` 更新当前草稿。
- Produces: `POST /api/v1/submissions/{id}/submit` 保存新版本并进入待审核状态。
- Produces: `GET /api/v1/submissions/{id}/versions` 返回只读版本和审核时间线。

- [ ] **Step 1: 写上传安全失败测试**

测试名称: `dangerousOrMismatchedFilesAreRejected`
断言: `.exe`、`.sh`、扩展名与文件签名不一致、超限文件被拒绝；成功上传后的磁盘名不是原始文件名；下载非本人文件返回 `40300`。

- [ ] **Step 2: 写版本留痕失败测试**

测试名称: `resubmissionKeepsPreviousVersion`
断言: 第一版提交、退回、修改并重交后版本总数为 2；第一版内容和附件快照仍可读取；版本记录无更新接口；历史附件不可覆盖。

- [ ] **Step 3: 运行失败测试**

Run: `./mvnw test`
Expected: 文件和版本测试失败。

- [ ] **Step 4: 实现本地文件存储和提交服务**

存储路径为 `data/files/{batchCode}/{deptCode}/{majorCode}/{studentNo}/{materialCode}`；文件写入、数据库记录和状态更新在同一事务边界内按“先文件后记录、失败补偿删除”处理。

- [ ] **Step 5: 运行测试验证通过**

Run: `./mvnw test`
Expected: PASS。

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/cn/wfit/internship/file backend/src/main/java/cn/wfit/internship/material backend/src/test
git commit -m "feat: add file storage submissions and versions"
```

---

## Task 7: Audit Workflow and Notifications

**Files:**
- Create: `backend/src/main/java/cn/wfit/internship/material/AuditController.java`
- Create: `backend/src/main/java/cn/wfit/internship/material/AuditService.java`
- Create: `backend/src/main/java/cn/wfit/internship/material/dto/AuditDecisionRequest.java`
- Create: `backend/src/main/java/cn/wfit/internship/message/NoticeController.java`
- Create: `backend/src/main/java/cn/wfit/internship/message/NoticeService.java`
- Test: `backend/src/test/java/cn/wfit/internship/material/AuditWorkflowIntegrationTest.java`
- Test: `backend/src/test/java/cn/wfit/internship/material/BatchAuditTransactionIntegrationTest.java`

**Interfaces:**
- Consumes: `SubmissionStateMachine`、`SubmissionService`、`CurrentUser`。
- Produces: `GET /api/v1/audits` 返回待审核分页列表。
- Produces: `POST /api/v1/audits/{submissionId}/approve`，请求 DTO 为 `AuditDecisionRequest(long expectedVersion, String reason)`，通过时 `reason` 可为空。
- Produces: `POST /api/v1/audits/{submissionId}/return`，使用 `AuditDecisionRequest(long expectedVersion, String reason)`，其中 `reason` 必须非空。
- Produces: `POST /api/v1/audits/batch-approve`，请求包含提交 ID 数组和共同 `expectedVersion` 检查策略。
- Produces: `GET /api/v1/notices`、`POST /api/v1/notices/{id}/read`。

- [ ] **Step 1: 写审核工作流失败测试**

测试名称: `returnRequiresReasonAndApproveChecksVersion`
断言: 空退回意见返回 `42200`；使用旧 `expectedVersion` 审核返回 `40900`；通过和退回状态正确；审计日志包含动作、审核人、状态前后值和意见。

- [ ] **Step 2: 写批量事务失败测试**

测试名称: `batchAuditRollsBackOnPartialFailure`
断言: 3 条记录中 1 条越权或状态冲突时全部回滚，返回失败记录 ID 和原因，未产生部分审核或部分通知。

- [ ] **Step 3: 运行失败测试**

Run: `./mvnw test`
Expected: 审核和批量事务测试失败。

- [ ] **Step 4: 实现审核、审计和通知服务**

教师审核和学院复核共用服务但使用不同权限标识；退回、通过和任务到达创建站内通知。

- [ ] **Step 5: 运行测试验证通过**

Run: `./mvnw test`
Expected: PASS。

- [ ] **Step 6: Commit**

```bash
git add backend/src/main/java/cn/wfit/internship/material backend/src/main/java/cn/wfit/internship/message backend/src/test
git commit -m "feat: add material audit workflow and notices"
```

---

## Task 8: Role-Based Web Application

**Files:**
- Create: `frontend/src/api/http.ts`, `frontend/src/api/auth.ts`, `frontend/src/api/materials.ts`
- Create: `frontend/src/stores/auth.ts`, `frontend/src/stores/notice.ts`
- Create: `frontend/src/router/index.ts`
- Create: `frontend/src/views/auth/LoginView.vue`
- Create: `frontend/src/views/student/MyMaterialsView.vue`, `frontend/src/views/student/MaterialEditorView.vue`
- Create: `frontend/src/views/teacher/AuditQueueView.vue`
- Create: `frontend/src/views/college/CollegeAuditView.vue`
- Create: `frontend/src/components/MaterialStatusTag.vue`, `frontend/src/components/MaterialVersionTimeline.vue`
- Test: `frontend/tests/unit/auth.spec.ts`, `frontend/tests/unit/material-status.spec.ts`
- Test: `frontend/tests/e2e/student-submit-flow.spec.ts`, `frontend/tests/e2e/teacher-audit-flow.spec.ts`

**Interfaces:**
- Consumes: Task 3、5、6、7 的接口。
- Produces: `useAuthStore()` 提供 `login`、`logout`、`profile`、`hasPermission`。
- Produces: `materialStatusText(code)` 和 `materialStatusType(code)`。
- Produces: 学生、教师、学院管理员路由守卫，无权限路由跳转到 403 页面。

- [ ] **Step 1: 写前端状态和组件失败测试**

测试名称: `authStoreHandlesInvalidLogin`
断言: 登录失败显示 `40100` 对应消息且不保存 Token。
测试名称: `statusTagUsesExpectedLabel`
断言: 八种状态映射到固定中文标签和 Element Plus 标签类型。

- [ ] **Step 2: 写端到端失败测试**

测试名称: `studentCanSubmitAndTeacherCanReturnMaterial`
断言: 学生登录、创建草稿、上传测试文件、提交；教师登录后退回并填写意见；学生看到退回意见并可重新提交。

- [ ] **Step 3: 运行失败测试**

Run: `npm run test:unit` 和 `npm run test:e2e`
Expected: 前端测试失败。

- [ ] **Step 4: 实现 API 客户端、路由、页面和响应式样式**

Axios 自动附加 Access Token；401 时仅允许一次刷新重试；列表页提供筛选、分页、批量操作和文件上传进度。

- [ ] **Step 5: 运行测试验证通过**

Run: `npm run test:unit`、`npm run test:e2e`、`npm run build`
Expected: 测试 PASS，构建成功。

- [ ] **Step 6: Commit**

```bash
git add frontend
git commit -m "feat: add role based material web application"
```

---

## Task 9: Demo Data and Repeatable Runtime

**Files:**
- Create: `scripts/seed-demo.sql`
- Create: `scripts/reset-demo.ps1`
- Create: `backend/src/main/resources/application-demo.yml`
- Modify: `deploy/docker-compose.yml`
- Modify: `README.md`
- Test: `backend/src/test/java/cn/wfit/internship/demo/DemoDataIntegrationTest.java`
- Test: `frontend/tests/e2e/demo-tour.spec.ts`

**Interfaces:**
- Consumes: Task 1 至 8 的数据库和应用。
- Produces: 演示账号 `student01`、`teacher01`、`college01`、`admin01`；密码仅写入演示配置。
- Produces: 一个实习批次、四类角色、组织数据、7 类材料配置和至少一条退回重交记录。
- Produces: `docker compose --env-file .env up --build` 后可访问系统。

- [ ] **Step 1: 写演示数据失败测试**

测试名称: `demoSeedSupportsMainTour`
断言: 初始化后四类账号均可登录；7 类材料存在；至少一份材料包含两个版本、一条退回意见和一条待审核记录。

- [ ] **Step 2: 写演示路线失败测试**

测试名称: `demoTourShowsSubmitReviewAndResubmit`
断言: 从学生提交到教师退回再到学生重交的路线可连续运行，无需手工改数据库。

- [ ] **Step 3: 运行失败测试**

Run: `./mvnw test` 和 `npm run test:e2e`
Expected: 初始化数据和演示路线测试失败。

- [ ] **Step 4: 实现演示 SQL、重置脚本和 Docker Compose**

演示模式只在 `SPRING_PROFILES_ACTIVE=demo` 时加载演示账号；生产初始化脚本不得创建演示密码。

- [ ] **Step 5: 运行测试验证通过**

Run: `./mvnw test`、`npm run test:e2e`
Expected: PASS。

- [ ] **Step 6: Commit**

```bash
git add scripts backend/src/main/resources backend/src/test deploy README.md
git commit -m "feat: add repeatable demo data and runtime"
```

---

## Task 10: API Documentation and Release Gate

**Files:**
- Create: `docs/api/openapi.json`
- Create: `docs/test/phase-1-test-report.md`
- Create: `docs/operations/phase-1-deployment.md`
- Modify: `README.md`
- Test: `backend/src/test/java/cn/wfit/internship/OpenApiIntegrationTest.java`
- Test: `tests/performance/material-flow.js`

**Interfaces:**
- Consumes: 全部运行中的 API、演示环境和测试套件。
- Produces: OpenAPI 文档包含认证、用户、批次、材料、文件、审核和通知接口。
- Produces: 测试报告记录功能、安全和性能结果。
- Produces: 部署文档包含启动、停止、备份、日志和常见故障。

- [ ] **Step 1: 写发布门禁失败测试**

测试名称: `openApiContainsProtectedBusinessEndpoints`
断言: OpenAPI 至少包含登录、材料提交、版本、审核、退回和通知接口；所有业务接口声明 Bearer 认证。

- [ ] **Step 2: 写性能基线失败测试**

测试文件: `tests/performance/material-flow.js`
断言: 500 个并发用户执行查询和材料流程混合请求时，常规查询 P95 响应时间不高于 1500 ms，错误率低于 1%。

- [ ] **Step 3: 运行全量验证**

Run: `./mvnw verify`、`npm run test:unit`、`npm run test:e2e`、`npm run build`、`k6 run tests/performance/material-flow.js`
Expected: 所有测试 PASS，性能指标达到目标。

- [ ] **Step 4: 生成并保存文档**

从运行中的 `/v3/api-docs` 导出 `docs/api/openapi.json`，记录测试环境、浏览器、数据量和性能结果。

- [ ] **Step 5: 最终人工检查**

检查四类角色演示路线、移动端布局、错误提示、下载文件、Token 过期和 403 页面；确认 README 中的全新启动步骤可重复执行。

- [ ] **Step 6: Commit**

```bash
git add docs tests README.md
git commit -m "docs: add phase one api tests and deployment guide"
```
