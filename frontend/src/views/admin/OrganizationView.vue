<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import {
  adminApi,
  DeptItem,
  flattenDepts,
  UserItem,
  UserPayload,
} from '../../api/admin';

const depts = ref<DeptItem[]>([]);
const users = ref<UserItem[]>([]);
const total = ref(0);
const page = ref(1);
const pageSize = ref(20);
const keyword = ref('');
const loading = ref(false);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');
const deptModalOpen = ref(false);
const userModalOpen = ref(false);
const editingDept = ref<DeptItem | null>(null);
const editingUser = ref<UserItem | null>(null);
const submitting = ref(false);

const deptForm = reactive({
  parentId: null as number | null,
  deptCode: '',
  deptName: '',
  deptType: 'COLLEGE',
  sortOrder: 0,
  status: 'ACTIVE',
});

const userForm = reactive({
  username: '',
  password: '',
  realName: '',
  phone: '',
  studentNo: '',
  employeeNo: '',
  major: '',
  className: '',
  deptId: null as number | null,
  status: 'ACTIVE',
  roleCodes: [] as string[],
});

const deptOptions = computed(() => flattenDepts(depts.value));
const deptTree = computed(() => toTree(depts.value));

function toTree(items: DeptItem[]): Array<{ key: number; title: string; children: unknown[] }> {
  return items.map(item => ({
    key: item.id,
    title: `${item.deptName}（${item.deptCode}）`,
    children: toTree(item.children ?? []),
  }));
}

async function load() {
  loading.value = true;
  try {
    const [deptResult, userResult] = await Promise.all([
      adminApi.listDepts(),
      adminApi.listUsers(page.value, pageSize.value, keyword.value),
    ]);
    depts.value = deptResult;
    users.value = userResult.items;
    total.value = userResult.total;
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '加载组织和用户失败';
  } finally {
    loading.value = false;
  }
}

function openDept(item?: DeptItem) {
  editingDept.value = item ?? null;
  deptForm.parentId = item?.parentId ?? null;
  deptForm.deptCode = item?.deptCode ?? '';
  deptForm.deptName = item?.deptName ?? '';
  deptForm.deptType = item?.deptType ?? 'COLLEGE';
  deptForm.sortOrder = item?.sortOrder ?? 0;
  deptForm.status = item?.status ?? 'ACTIVE';
  deptModalOpen.value = true;
}

function openUser(item?: UserItem) {
  editingUser.value = item ?? null;
  userForm.username = item?.username ?? '';
  userForm.password = '';
  userForm.realName = item?.realName ?? '';
  userForm.phone = item?.phone ?? '';
  userForm.studentNo = item?.studentNo ?? '';
  userForm.employeeNo = item?.employeeNo ?? '';
  userForm.major = item?.major ?? '';
  userForm.className = item?.className ?? '';
  userForm.deptId = item?.deptId ?? null;
  userForm.status = item?.status ?? 'ACTIVE';
  userForm.roleCodes = [...(item?.roleCodes ?? [])];
  userModalOpen.value = true;
}

async function saveDept() {
  submitting.value = true;
  try {
    const payload = {
      parentId: deptForm.parentId,
      deptCode: deptForm.deptCode.trim(),
      deptName: deptForm.deptName.trim(),
      deptType: deptForm.deptType,
      sortOrder: Number(deptForm.sortOrder),
      status: deptForm.status,
    };
    if (editingDept.value) {
      await adminApi.updateDept(editingDept.value.id, payload);
    } else {
      await adminApi.createDept(payload);
    }
    deptModalOpen.value = false;
    messageType.value = 'success';
    message.value = editingDept.value ? '组织已更新' : '组织已创建';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '保存组织失败';
  } finally {
    submitting.value = false;
  }
}

async function saveUser() {
  submitting.value = true;
  try {
    const payload: UserPayload = {
      username: userForm.username.trim(),
      password: userForm.password,
      realName: userForm.realName.trim(),
      phone: userForm.phone.trim() || null,
      studentNo: userForm.studentNo.trim() || null,
      employeeNo: userForm.employeeNo.trim() || null,
      major: userForm.major.trim() || null,
      className: userForm.className.trim() || null,
      deptId: userForm.deptId,
      status: userForm.status,
      roleCodes: userForm.roleCodes,
    };
    if (editingUser.value) {
      await adminApi.updateUser(editingUser.value.id, payload);
    } else {
      await adminApi.createUser(payload);
    }
    userModalOpen.value = false;
    messageType.value = 'success';
    message.value = editingUser.value ? '用户已更新' : '用户已创建';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '保存用户失败';
  } finally {
    submitting.value = false;
  }
}

onMounted(load);
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">组织与用户</h1>
        <p class="page-subtitle">维护组织架构、用户账号和角色权限。</p>
      </div>
      <div class="toolbar-actions">
        <a-button @click="openDept()">新建组织</a-button>
        <a-button type="primary" @click="openUser()">新建用户</a-button>
      </div>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <a-tabs>
      <a-tab-pane key="depts" tab="组织架构">
        <div class="content-card">
          <a-tree :tree-data="deptTree" default-expand-all />
          <div class="tree-actions">
            <a-button @click="openDept()">新增组织</a-button>
          </div>
        </div>
      </a-tab-pane>

      <a-tab-pane key="users" tab="用户管理">
        <div class="content-card">
          <div class="table-toolbar">
            <a-input v-model:value="keyword" placeholder="搜索用户名、姓名、学号" allow-clear @pressEnter="load" />
            <a-button type="primary" @click="load">查询</a-button>
          </div>
          <a-table
            :columns="[
              { title: '用户名', dataIndex: 'username', width: 130 },
              { title: '姓名', dataIndex: 'realName', width: 110 },
              { title: '学号', dataIndex: 'studentNo', width: 130 },
              { title: '学院/部门', dataIndex: 'deptName', width: 150 },
              { title: '角色', dataIndex: 'roleCodes', width: 180 },
              { title: '状态', dataIndex: 'status', width: 90 },
              { title: '操作', key: 'action', width: 90 },
            ]"
            :data-source="users"
            :loading="loading"
            row-key="id"
            :pagination="false"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'action'">
                <a-button type="link" size="small" @click="openUser(record)">编辑</a-button>
              </template>
              <template v-else-if="column.dataIndex === 'roleCodes'">
                {{ (record.roleCodes || []).join('、') || '—' }}
              </template>
            </template>
          </a-table>
          <div class="pagination-row">
            <a-pagination
              v-model:current="page"
              v-model:pageSize="pageSize"
              :total="total"
              show-size-changer
              @change="load"
            />
          </div>
        </div>
      </a-tab-pane>
    </a-tabs>

    <a-modal v-model:open="deptModalOpen" :title="editingDept ? '编辑组织' : '新建组织'" :confirm-loading="submitting" @ok="saveDept">
      <a-form layout="vertical">
        <a-form-item label="上级组织">
          <a-select v-model:value="deptForm.parentId" allow-clear placeholder="根组织">
            <a-select-option v-for="dept in deptOptions" :key="dept.id" :value="dept.id">{{ dept.deptName }}</a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item label="组织编码" required>
          <a-input v-model:value="deptForm.deptCode" placeholder="如 COLLEGE-01" />
        </a-form-item>
        <a-form-item label="组织名称" required>
          <a-input v-model:value="deptForm.deptName" placeholder="如 计算机学院" />
        </a-form-item>
        <a-form-item label="组织类型">
          <a-select v-model:value="deptForm.deptType">
            <a-select-option value="SCHOOL">学校</a-select-option>
            <a-select-option value="COLLEGE">学院</a-select-option>
            <a-select-option value="MAJOR">专业</a-select-option>
            <a-select-option value="CLASS">班级</a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item label="排序">
          <a-input-number v-model:value="deptForm.sortOrder" :min="0" :max="9999" />
        </a-form-item>
      </a-form>
    </a-modal>

    <a-modal v-model:open="userModalOpen" :title="editingUser ? '编辑用户' : '新建用户'" :confirm-loading="submitting" @ok="saveUser">
      <a-form layout="vertical">
        <div class="form-grid">
          <a-form-item label="用户名" required>
            <a-input v-model:value="userForm.username" :disabled="Boolean(editingUser)" placeholder="登录名" />
          </a-form-item>
          <a-form-item v-if="!editingUser" label="初始密码" required>
            <a-input-password v-model:value="userForm.password" placeholder="至少 6 位" />
          </a-form-item>
          <a-form-item label="姓名" required>
            <a-input v-model:value="userForm.realName" />
          </a-form-item>
          <a-form-item label="手机号">
            <a-input v-model:value="userForm.phone" />
          </a-form-item>
          <a-form-item label="学号">
            <a-input v-model:value="userForm.studentNo" />
          </a-form-item>
          <a-form-item label="工号">
            <a-input v-model:value="userForm.employeeNo" />
          </a-form-item>
          <a-form-item label="专业">
            <a-input v-model:value="userForm.major" />
          </a-form-item>
          <a-form-item label="班级">
            <a-input v-model:value="userForm.className" />
          </a-form-item>
        </div>
        <a-form-item label="所属组织">
          <a-select v-model:value="userForm.deptId" allow-clear placeholder="未分配">
            <a-select-option v-for="dept in deptOptions" :key="dept.id" :value="dept.id">{{ dept.deptName }}</a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item label="角色">
          <a-select v-model:value="userForm.roleCodes" mode="multiple" placeholder="选择角色">
            <a-select-option value="STUDENT">实习生</a-select-option>
            <a-select-option value="TEACHER">指导教师</a-select-option>
            <a-select-option value="COLLEGE_ADMIN">学院管理员</a-select-option>
            <a-select-option value="SCHOOL_ADMIN">学校管理员</a-select-option>
          </a-select>
        </a-form-item>
      </a-form>
    </a-modal>
  </main>
</template>

<style scoped>
.page-alert {
  margin-bottom: 16px;
}

.table-toolbar {
  display: flex;
  gap: 8px;
  margin-bottom: 14px;
}

.table-toolbar .ant-input {
  max-width: 320px;
}

.tree-actions {
  margin-top: 14px;
}

.pagination-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>