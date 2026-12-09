<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { AuditQueueItem, materialsApi, PageResult } from '../../api/materials';
import MaterialStatusTag from '../../components/MaterialStatusTag.vue';
import { materialTypeName } from '../../utils/materialStatus';

const page = ref<PageResult<AuditQueueItem>>({
  items: [],
  total: 0,
  page: 1,
  pageSize: 20,
});
const loading = ref(false);
const selectedIds = ref<number[]>([]);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');
const returnModalOpen = ref(false);
const returnReason = ref('');
const returnTarget = ref<AuditQueueItem | null>(null);
const submitting = ref(false);

const columns = [
  { title: '学生', dataIndex: 'studentName', width: 130 },
  { title: '学号', dataIndex: 'studentNo', width: 130 },
  { title: '材料类型', dataIndex: 'materialCode', width: 180 },
  { title: '状态', dataIndex: 'status', width: 150 },
  { title: '版本', dataIndex: 'expectedVersion', width: 80 },
  { title: '操作', key: 'action', width: 170 },
];

async function load() {
  loading.value = true;
  try {
    page.value = await materialsApi.listAudits(1, 20);
  } finally {
    loading.value = false;
  }
}

function openReturn(row: AuditQueueItem) {
  returnTarget.value = row;
  returnReason.value = '';
  returnModalOpen.value = true;
}

async function approve(row: AuditQueueItem) {
  submitting.value = true;
  try {
    await materialsApi.approve(row.submissionId, row.expectedVersion);
    messageType.value = 'success';
    message.value = '已通过';
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '操作失败';
  } finally {
    submitting.value = false;
  }
}

async function confirmReturn() {
  if (!returnTarget.value || !returnReason.value.trim()) {
    messageType.value = 'error';
    message.value = '请填写退回意见';
    return;
  }
  submitting.value = true;
  try {
    await materialsApi.returnSubmission(
      returnTarget.value.submissionId,
      returnTarget.value.expectedVersion,
      returnReason.value.trim(),
    );
    messageType.value = 'success';
    message.value = '已退回';
    returnModalOpen.value = false;
    const row = page.value.items.find(item => item.submissionId === returnTarget.value?.submissionId);
    if (row) {
      row.status = returnTarget.value?.submissionId === row.submissionId && row.status === 'PENDING_COLLEGE' ? 'RETURNED_BY_COLLEGE' : 'RETURNED_BY_TEACHER';
    }
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '退回失败';
  } finally {
    submitting.value = false;
  }
}

async function batchApprove() {
  if (!selectedIds.value.length) {
    messageType.value = 'error';
    message.value = '请先选择记录';
    return;
  }
  const items = selectedIds.value.map(submissionId => {
    const row = page.value.items.find(item => item.submissionId === submissionId);
    return {
      submissionId,
      expectedVersion: row?.expectedVersion ?? 0,
    };
  });
  submitting.value = true;
  try {
    const result = await materialsApi.batchApprove(items);
    messageType.value = result.failures.length ? 'error' : 'success';
    message.value = result.failures.length
      ? `批量通过完成，失败 ${result.failures.length} 条`
      : '批量通过完成';
    selectedIds.value = [];
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '批量操作失败';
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
        <h1 class="page-title">材料审核</h1>
        <p class="page-subtitle">审核所带学生提交的实习材料</p>
      </div>
      <div class="toolbar-actions">
        <a-button :disabled="!selectedIds.length" :loading="submitting" @click="batchApprove">
          批量通过
        </a-button>
        <a-button type="primary" @click="load">刷新</a-button>
      </div>
    </div>

    <a-alert
      v-if="message"
      :type="messageType"
      :message="message"
      show-icon
      class="page-alert"
    />

    <div class="content-card">
      <a-table
        :columns="columns"
        :data-source="page.items"
        :loading="loading"
        row-key="submissionId"
        :pagination="false"
        scroll-x="820"
        :row-selection="{
          selectedRowKeys: selectedIds,
          onChange: (keys: (string | number)[]) => selectedIds = keys.map(Number),
        }"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'action'">
            <a-button type="link" size="small" @click="approve(record)">通过</a-button>
            <a-button type="link" danger size="small" @click="openReturn(record)">退回</a-button>
          </template>
          <template v-else-if="column.dataIndex === 'status'">
            <MaterialStatusTag :status="record.status" />
          </template>
          <template v-else-if="column.dataIndex === 'materialCode'">
            <span>{{ materialTypeName(record.materialCode) }}</span>
          </template>
        </template>
      </a-table>

      <a-empty
        v-if="!loading && !page.items.length"
        description="暂无待审核材料"
        class="empty-state"
      />
    </div>

    <a-modal
      v-model:open="returnModalOpen"
      title="退回材料"
      ok-text="确认退回"
      cancel-text="取消"
      :confirm-loading="submitting"
      @ok="confirmReturn"
      @cancel="returnModalOpen = false"
    >
      <a-form layout="vertical">
        <a-form-item label="退回意见" required>
          <a-textarea
            aria-label="退回意见"
            v-model:value="returnReason"
            :rows="5"
            placeholder="请填写需要学生修改的具体内容"
          />
        </a-form-item>
      </a-form>
    </a-modal>
  </main>
</template>


<style scoped>
.page-alert {
  margin-bottom: 16px;
}

.empty-state {
  margin-top: 20px;
}
</style>
