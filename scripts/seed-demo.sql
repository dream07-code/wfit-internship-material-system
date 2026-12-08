-- Demo data reset/reference seed.
-- User accounts and passwords are created by DemoDataInitializer when the
-- backend starts with SPRING_PROFILES_ACTIVE=demo.

DELETE FROM material_audit_log
WHERE submission_id IN (
    SELECT s.id FROM material_submission s
    JOIN sys_user u ON u.id = s.student_id
    WHERE u.username IN ('student01', 'teacher01', 'college01', 'admin01')
);

DELETE FROM material_version
WHERE submission_id IN (
    SELECT s.id FROM material_submission s
    JOIN sys_user u ON u.id = s.student_id
    WHERE u.username IN ('student01', 'teacher01', 'college01', 'admin01')
);

DELETE FROM sys_notice
WHERE business_type = 'SUBMISSION'
  AND business_id IN (
    SELECT s.id FROM material_submission s
    JOIN sys_user u ON u.id = s.student_id
    WHERE u.username IN ('student01', 'teacher01', 'college01', 'admin01')
  );

DELETE FROM material_submission
WHERE student_id IN (SELECT id FROM sys_user WHERE username = 'student01');

DELETE FROM material_file
WHERE uploader_id IN (
    SELECT id FROM sys_user
    WHERE username IN ('student01', 'teacher01', 'college01', 'admin01')
);

DELETE FROM intern_teacher_student
WHERE student_id IN (SELECT id FROM sys_user WHERE username = 'student01');

DELETE FROM sys_user_role
WHERE user_id IN (
    SELECT id FROM sys_user
    WHERE username IN ('student01', 'teacher01', 'college01', 'admin01')
);

DELETE FROM sys_user
WHERE username IN ('student01', 'teacher01', 'college01', 'admin01');

DELETE FROM sys_role_permission
WHERE role_id IN (SELECT id FROM sys_role WHERE role_code IN ('STUDENT', 'TEACHER', 'COLLEGE_ADMIN', 'SCHOOL_ADMIN'))
  AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role_permission.role_id);

DELETE FROM sys_permission
WHERE permission_code IN ('user:create', 'batch:manage', 'material-type:manage', 'material:audit', 'material:college-audit')
  AND NOT EXISTS (SELECT 1 FROM sys_role_permission WHERE sys_role_permission.permission_id = sys_permission.id);

DELETE FROM sys_role
WHERE role_code IN ('STUDENT', 'TEACHER', 'COLLEGE_ADMIN', 'SCHOOL_ADMIN')
  AND NOT EXISTS (SELECT 1 FROM sys_user_role WHERE sys_user_role.role_id = sys_role.id);

DELETE FROM sys_dept WHERE dept_code = 'DEMO_COLLEGE';
DELETE FROM intern_batch WHERE batch_code = 'DEMO-BATCH';

INSERT INTO sys_role (role_code, role_name, data_scope, status, create_time, update_time, is_deleted, version)
SELECT 'STUDENT', '实习生', 'SELF', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_code = 'STUDENT' AND is_deleted = 0);

INSERT INTO sys_role (role_code, role_name, data_scope, status, create_time, update_time, is_deleted, version)
SELECT 'TEACHER', '指导教师', 'SELF', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_code = 'TEACHER' AND is_deleted = 0);

INSERT INTO sys_role (role_code, role_name, data_scope, status, create_time, update_time, is_deleted, version)
SELECT 'COLLEGE_ADMIN', '学院管理员', 'SELF', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_code = 'COLLEGE_ADMIN' AND is_deleted = 0);

INSERT INTO sys_role (role_code, role_name, data_scope, status, create_time, update_time, is_deleted, version)
SELECT 'SCHOOL_ADMIN', '学校管理员', 'SELF', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_role WHERE role_code = 'SCHOOL_ADMIN' AND is_deleted = 0);

INSERT INTO sys_permission (permission_code, permission_name, resource, action, status, create_time, update_time, is_deleted, version)
SELECT 'user:create', '创建用户', 'user', 'create', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE permission_code = 'user:create' AND is_deleted = 0);

INSERT INTO sys_permission (permission_code, permission_name, resource, action, status, create_time, update_time, is_deleted, version)
SELECT 'batch:manage', '管理批次', 'batch', 'manage', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE permission_code = 'batch:manage' AND is_deleted = 0);

INSERT INTO sys_permission (permission_code, permission_name, resource, action, status, create_time, update_time, is_deleted, version)
SELECT 'material-type:manage', '管理材料配置', 'material-type', 'manage', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE permission_code = 'material-type:manage' AND is_deleted = 0);

INSERT INTO sys_permission (permission_code, permission_name, resource, action, status, create_time, update_time, is_deleted, version)
SELECT 'material:audit', '审核材料', 'material', 'audit', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE permission_code = 'material:audit' AND is_deleted = 0);

INSERT INTO sys_permission (permission_code, permission_name, resource, action, status, create_time, update_time, is_deleted, version)
SELECT 'material:college-audit', '学院复核', 'material', 'college-audit', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_permission WHERE permission_code = 'material:college-audit' AND is_deleted = 0);

INSERT INTO sys_dept (parent_id, dept_code, dept_name, dept_type, sort_order, status, create_time, update_time, is_deleted, version)
SELECT NULL, 'DEMO_COLLEGE', '演示学院', 'COLLEGE', 0, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM sys_dept WHERE dept_code = 'DEMO_COLLEGE' AND is_deleted = 0);

INSERT INTO intern_batch
    (batch_code, batch_name, academic_year, semester, open_at, close_at,
     allow_late_submission, status, rule_config, dept_id,
     create_time, update_time, is_deleted, version)
SELECT 'DEMO-BATCH', '2026届毕业生实习演示批次', '2026', '春季',
       '2026-01-01 00:00:00', '2026-12-31 23:59:59',
       TRUE, 'OPEN', '{}', NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
WHERE NOT EXISTS (SELECT 1 FROM intern_batch WHERE batch_code = 'DEMO-BATCH' AND is_deleted = 0);
