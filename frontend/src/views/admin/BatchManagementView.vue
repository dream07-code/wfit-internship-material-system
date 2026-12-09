<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue';
import { adminApi, BatchItem, BatchPayload, DeptItem, flattenDepts } from '../../api/admin';

const batches = ref<BatchItem[]>([]);
const depts = ref<DeptItem[]>([]);
const total = ref(0);
const page = ref(1);
const pageSize = ref(20);
const loading = ref(false);
const modalOpen = ref(false);
const editing = ref<BatchItem | null>(null);
const submitting = ref(false);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');

const form = reactive({
  batchCode: '',
  batchName: '',
  academicYear: '2026',
  semester: '春季',
  openAt: '',
  closeAt: '',
  allowLateSubmission: true,
  status: 'DRAFT',
  deptId: null as number | null,
  ruleConfig: '{}',
});

const deptOptions = computed(() => flattenDepts(depts.value));

async function load() {
  loading.value = true;
  try {
    const [batchPage, deptList] = await Promise.all([
      adminApi.listBatches(page.value, pageSize.value),
      adminApi.listDepts(),
    ]);
    batches.value = batchPage.items;
    total.value = batchPage.total;
    depts.value = deptList;
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '加载批次失败';
  } finally {
    loading.value = false;
  }
}

function openModal(item?: BatchItem) {
  editing.value = item ?? null;
  form.batchCode = item?.batchCode ?? '';
  form.batchName = item?.batchName ?? '';
  form.academicYear = item?.academicYear ?? '2026';
  form.semester = item?.semester ?? '春季';
  form.openAt = item?.openAt?.slice(0, 16) ?? '';
  form.closeAt = item?.closeAt?.slice(0, 16) ?? '';
  form.allowLateSubmission = item?.allowLateSubmission ?? true;
  form.status = item?.status ?? 'DRAFT';
  form.deptId = item?.deptId ?? null;
  form.ruleConfig = item?.ruleConfig ?? '{}';
  modalOpen.value = true;
}

async function save() {
  submitting.value = true;
  try {
    const payload: BatchPayload = {
      batchCode: form.batchCode.trim(),
      batchName: form.batchName.trim(),
      academicYear: form.academicYear.trim(),
      semester: form.semester.trim(),
      openAt: form.openAt ? `${form.openAt}:00` : null,
      closeAt: form.closeAt ? `${form.closeAt}:00` : null,
      allowLateSubmission: form.allowLateSubmission,
      status: form.status,
      deptId: form.deptId,
      ruleConfig: form.ruleConfig || '{}',
    };
    if (editing.value) {
      await adminApi.updateBatch(editing.value.id, payload);
    } else {
      await adminApi.createBatch(payload);
    }
    modalOpen.value = false;
    messageType.value = 'success';
    message.value = editing.value ? '批次已更新' : '批次已创建';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '保存批次失败';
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
        <h1 class="page-title">实习批次</h1>
        <p class="page-subtitle">配置批次时间窗口、适用学院和提交规则。</p>
      </div>
      <a-button type="primary" @click="openModal()">新建批次</a-button>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <div class="content-card">
      <a-table
        :columns="[
          { title: '批次编码', dataIndex: 'batchCode', width: 130 },
          { title: '批次名称', dataIndex: 'batchName', width: 190 },
          { title: '学年/学期', key: 'term', width: 130 },
          { title: '开放时间', dataIndex: 'openAt', width: 160 },
          { title: '截止时间', dataIndex: 'closeAt', width: 160 },
          { title: '状态', dataIndex: 'status', width: 90 },
          { title: '操作', key: 'action', width: 90 },
        ]"
        :data-source="batches"
        :loading="loading"
        row-key="id"
        :pagination="false"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'term'">
            {{ record.academicYear }} / {{ record.semester }}
          </template>
          <template v-else-if="column.key === 'action'">
            <a-button type="link" size="small" @click="openModal(record)">编辑</a-button>
          </template>
        </template>
      </a-table>
      <div class="pagination-row">
        <a-pagination v-model:current="page" v-model:pageSize="pageSize" :total="total" show-size-changer @change="load" />
      </div>
    </div>

    <a-modal v-model:open="modalOpen" :title="editing ? '编辑批次' : '新建批次'" :confirm-loading="submitting" @ok="save">
      <a-form layout="vertical">
        <div class="form-grid">
          <a-form-item label="批次编码" required>
            <a-input v-model:value="form.batchCode" :disabled="Boolean(editing)" placeholder="如 2026-SPRING" />
          </a-form-item>
          <a-form-item label="批次名称" required>
            <a-input v-model:value="form.batchName" placeholder="如 2026 届春季实习" />
          </a-form-item>
          <a-form-item label="学年" required>
            <a-input v-model:value="form.academicYear" />
          </a-form-item>
          <a-form-item label="学期" required>
            <a-input v-model:value="form.semester" />
          </a-form-item>
          <a-form-item label="开放时间">
            <input v-model="form.openAt" class="ant-input" type="datetime-local" />
          </a-form-item>
          <a-form-item label="截止时间">
            <input v-model="form.closeAt" class="ant-input" type="datetime-local" />
          </a-form-item>
        </div>
        <a-form-item label="适用组织">
          <a-select v-model:value="form.deptId" allow-clear placeholder="全校">
            <a-select-option v-for="dept in deptOptions" :key="dept.id" :value="dept.id">{{ dept.deptName }}</a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item label="状态">
          <a-select v-model:value="form.status">
            <a-select-option value="DRAFT">草稿</a-select-option>
            <a-select-option value="OPEN">开放</a-select-option>
            <a-select-option value="CLOSED">已关闭</a-select-option>
            <a-select-option value="ARCHIVED">已归档</a-select-option>
          </a-select>
        </a-form-item>
        <a-form-item label="允许逾期提交">
          <a-switch v-model:checked="form.allowLateSubmission" />
        </a-form-item>
        <a-form-item label="规则 JSON">
          <a-textarea v-model:value="form.ruleConfig" :rows="4" />
        </a-form-item>
      </a-form>
    </a-modal>
  </main>
</template>

<style scoped>
.page-alert {
  margin-bottom: 16px;
}

.pagination-row {
  display: flex;
  justify-content: flex-end;
  margin-top: 14px;
}
</style>