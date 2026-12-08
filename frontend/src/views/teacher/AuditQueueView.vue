<script setup lang="ts">
import { onMounted, reactive, ref } from 'vue';
import { AuditQueueItem, materialsApi, PageResult } from '../../api/materials';
import MaterialStatusTag from '../../components/MaterialStatusTag.vue';

const page = ref<PageResult<AuditQueueItem>>({
  items: [],
  total: 0,
  page: 1,
  pageSize: 20,
});
const loading = ref(false);
const selectedIds = ref<number[]>([]);
const returnDialog = reactive({
  visible: false,
  submissionId: 0,
  expectedVersion: 0,
  reason: '',
});
const message = ref('');

async function load() {
  loading.value = true;
  try {
    page.value = await materialsApi.listAudits(1, 20);
  } finally {
    loading.value = false;
  }
}

async function approve(row: AuditQueueItem) {
  await materialsApi.approve(row.submissionId, row.expectedVersion);
  message.value = '已通过';
  await load();
}

function openReturn(row: AuditQueueItem) {
  returnDialog.submissionId = row.submissionId;
  returnDialog.expectedVersion = row.expectedVersion;
  returnDialog.reason = '';
  returnDialog.visible = true;
}

async function confirmReturn() {
  if (!returnDialog.reason.trim()) {
    message.value = '请填写退回意见';
    return;
  }
  await materialsApi.returnSubmission(
    returnDialog.submissionId,
    returnDialog.expectedVersion,
    returnDialog.reason.trim(),
  );
  const row = page.value.items.find(
    item => item.submissionId === returnDialog.submissionId,
  );
  if (row) {
    row.status = 'RETURNED_BY_TEACHER';
  }
  returnDialog.visible = false;
  message.value = '已退回';
}

async function batchApprove() {
  if (!selectedIds.value.length) {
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
  const result = await materialsApi.batchApprove(items);
  message.value = result.failures.length
    ? `批量通过完成，失败 ${result.failures.length} 条`
    : '批量通过完成';
  selectedIds.value = [];
  await load();
}

onMounted(load);
</script>

<template>
  <main class="page">
    <div class="page-header">
      <h1>材料审核</h1>
      <el-button type="primary" :disabled="!selectedIds.length" @click="batchApprove">
        批量通过
      </el-button>
    </div>

    <el-alert v-if="message" :title="message" type="success" :closable="false" class="message" />

    <el-table
      v-loading="loading"
      :data="page.items"
      border
      @selection-change="rows => selectedIds = rows.map(row => row.submissionId)"
    >
      <el-table-column type="selection" width="48" />
      <el-table-column prop="studentName" label="学生" min-width="120" />
      <el-table-column prop="studentNo" label="学号" width="120" />
      <el-table-column prop="materialCode" label="材料类型" min-width="160" />
      <el-table-column label="状态" width="140">
        <template #default="{ row }">
          <MaterialStatusTag :status="row.status" />
        </template>
      </el-table-column>
      <el-table-column prop="expectedVersion" label="版本" width="80" />
      <el-table-column label="操作" width="160">
        <template #default="{ row }">
          <el-button link type="primary" @click="approve(row)">通过</el-button>
          <el-button link type="danger" @click="openReturn(row)">退回</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="returnDialog.visible" title="退回材料" width="480px">
      <el-form label-position="top">
        <el-form-item label="退回意见">
          <el-input
            v-model="returnDialog.reason"
            type="textarea"
            :rows="4"
            placeholder="请填写需要学生修改的具体内容"
          />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="returnDialog.visible = false">取消</el-button>
        <el-button type="primary" @click="confirmReturn">确认退回</el-button>
      </template>
    </el-dialog>
  </main>
</template>

<style scoped>
.page {
  padding: 24px;
  max-width: 1200px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.page-header h1 {
  margin: 0;
  font-size: 22px;
}

.message {
  margin-bottom: 16px;
}
</style>
