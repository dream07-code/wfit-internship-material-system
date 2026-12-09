INSERT INTO sys_role (role_code, role_name, data_scope, status, create_time, update_time, is_deleted, version)
VALUES ('SCHOOL_ADMIN', '学校管理员', 'ALL', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
ON DUPLICATE KEY UPDATE role_name = VALUES(role_name), data_scope = VALUES(data_scope), status = 'ACTIVE', is_deleted = 0;

INSERT INTO sys_permission (permission_code, permission_name, resource, action, status, create_time, update_time, is_deleted, version)
VALUES
  ('user:read', '查看用户', 'user', 'read', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0),
  ('user:create', '创建用户', 'user', 'create', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0),
  ('batch:manage', '管理批次', 'batch', 'manage', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0),
  ('material-type:manage', '管理材料配置', 'material-type', 'manage', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0),
  ('material:paper-check', '纸质材料核对', 'material', 'paper-check', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0),
  ('score:school-review', '学校复核成绩', 'score', 'school-review', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0),
  ('score:publish', '发布成绩', 'score', 'publish', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0),
  ('award:school-review', '学校评优复核', 'award', 'school-review', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0),
  ('award:manage', '管理评优规则', 'award', 'manage', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0),
  ('award:publicity', '发布评优公示', 'award', 'publicity', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0),
  ('report:view', '查看报表', 'report', 'view', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0),
  ('report:export', '导出报表', 'report', 'export', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0)
ON DUPLICATE KEY UPDATE permission_name = VALUES(permission_name), status = 'ACTIVE', is_deleted = 0;

INSERT INTO sys_role_permission (role_id, permission_id, create_time, update_time, is_deleted, version)
SELECT r.id, p.id, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0, 0
FROM sys_role r
JOIN sys_permission p ON p.permission_code IN ('user:read', 'user:create', 'batch:manage', 'material-type:manage', 'material:paper-check', 'score:school-review', 'score:publish', 'award:school-review', 'award:manage', 'award:publicity', 'report:view', 'report:export')
WHERE r.role_code = 'SCHOOL_ADMIN'
ON DUPLICATE KEY UPDATE is_deleted = 0;

