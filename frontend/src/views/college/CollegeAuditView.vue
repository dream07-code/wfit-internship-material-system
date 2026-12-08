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
const message = ref('');
const returnDialog = reactive({
  visible: false,
  submissionId: 0,
  expectedVersion: 0,
  reason: '',
});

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
  message.value = '学院复核通过';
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
    row.status = 'RETURNED_BY_COLLEGE';
  }
  returnDialog.visible = false;
  message.value = '已退回';
}

onMounted(load);
</script>

<template>
  <main class="page">
    <div class="page-header">
      <h1>学院复核</h1>
    </div>

    <el-alert v-if="message" :title="message" type="success" :closable="false" class="message" />

    <el-table v-loading="loading" :data="page.items" border>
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
            placeholder="请填写需要修改的具体内容"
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
