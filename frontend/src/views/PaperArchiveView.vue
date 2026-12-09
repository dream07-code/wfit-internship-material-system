<script setup lang="ts">
import { onMounted, ref } from 'vue';
import {
  advancedApi,
  ArchiveItem,
  downloadBlob,
  PaperCheckItem,
} from '../api/advanced';
import MaterialStatusTag from '../components/MaterialStatusTag.vue';

const tab = ref('paper');
const pending = ref<PaperCheckItem[]>([]);
const archived = ref<ArchiveItem[]>([]);
const loading = ref(false);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');
const modalOpen = ref(false);
const submitting = ref(false);
const selectedIds = ref<number[]>([]);
const checkTarget = ref<PaperCheckItem | null>(null);
const checkForm = ref({
  checkResult: 'MATCH' as 'MATCH' | 'MISMATCH',
  correctionNote: '',
});

async function load() {
  loading.value = true;
  try {
    const [pendingPage, archivedPage] = await Promise.all([
      advancedApi.listPendingPaperChecks(1, 200),
      advancedApi.listArchived(1, 200),
    ]);
    pending.value = pendingPage.items;
    archived.value = archivedPage.items;
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '加载纸质核对数据失败';
  } finally {
    loading.value = false;
  }
}

function openCheck(item: PaperCheckItem) {
  checkTarget.value = item;
  checkForm.value = { checkResult: 'MATCH', correctionNote: '' };
  modalOpen.value = true;
}

async function submitCheck() {
  if (!checkTarget.value) return;
  submitting.value = true;
  try {
    await advancedApi.checkPaper(checkTarget.value.submissionId, {
      expectedVersion: checkTarget.value.expectedVersion,
      checkResult: checkForm.value.checkResult,
      correctionNote: checkForm.value.correctionNote || undefined,
    });
    modalOpen.value = false;
    messageType.value = 'success';
    message.value = checkForm.value.checkResult === 'MATCH' ? '纸质核对通过并已归档' : '已记录纸质材料不一致';
    selectedIds.value = [];
    await load();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '提交纸质核对失败';
  } finally {
    submitting.value = false;
  }
}

async function downloadZip() {
  if (!selectedIds.value.length) {
    messageType.value = 'error';
    message.value = '请先选择要下载的归档材料';
    return;
  }
  try {
    const blob = await advancedApi.downloadArchiveZip([...selectedIds.value]);
    downloadBlob(blob, `wfit-archive-${Date.now()}.zip`);
    messageType.value = 'success';
    message.value = '归档 ZIP 已生成';
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '生成归档 ZIP 失败';
  }
}

onMounted(load);
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">纸质核对与归档</h1>
        <p class="page-subtitle">完成纸质材料核对，生成唯一归档编号并打包下载。</p>
      </div>
      <a-button type="primary" :disabled="!selectedIds.length" @click="downloadZip">
        下载已选归档 ZIP
      </a-button>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <a-tabs v-model:activeKey="tab">
      <a-tab-pane key="paper" tab="纸质核对">
        <div class="content-card">
          <a-table
            :columns="[
              { title: '学生', dataIndex: 'studentName', width: 120 },
              { title: '学号', dataIndex: 'studentNo', width: 130 },
              { title: '材料', dataIndex: 'materialCode', width: 180 },
              { title: '状态', dataIndex: 'status', width: 130 },
              { title: '版本', dataIndex: 'expectedVersion', width: 80 },
              { title: '操作', key: 'action', width: 100 },
            ]"
            :data-source="pending"
            :loading="loading"
            row-key="submissionId"
            :pagination="false"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.key === 'action'">
                <a-button type="link" size="small" @click="openCheck(record as PaperCheckItem)">核对</a-button>
              </template>
              <template v-else-if="column.dataIndex === 'status'">
                <MaterialStatusTag :status="record.status" />
              </template>
            </template>
          </a-table>
          <a-empty v-if="!loading && !pending.length" description="暂无待纸质核对材料" />
        </div>
      </a-tab-pane>

      <a-tab-pane key="archive" tab="归档清单">
        <div class="content-card">
          <a-table
            :columns="[
              { title: '选择', key: 'select', width: 70 },
              { title: '批次', dataIndex: 'batchCode', width: 130 },
              { title: '学生', dataIndex: 'studentName', width: 120 },
              { title: '材料', dataIndex: 'materialCode', width: 180 },
              { title: '归档编号', dataIndex: 'archiveNo', width: 220 },
              { title: '归档时间', dataIndex: 'archivedAt', width: 180 },
            ]"
            :data-source="archived"
            :loading="loading"
            row-key="id"
            :pagination="false"
            :row-selection="{
              selectedRowKeys: selectedIds,
              onChange: (keys: (string | number)[]) => selectedIds = keys.map(Number),
            }"
          >
            <template #bodyCell="{ column, record }">
              <template v-if="column.dataIndex === 'archivedAt'">
                {{ record.archivedAt ? new Date(record.archivedAt).toLocaleString('zh-CN') : '—' }}
              </template>
            </template>
          </a-table>
          <a-empty v-if="!loading && !archived.length" description="暂无已归档材料" />
        </div>
      </a-tab-pane>
    </a-tabs>

    <a-modal
      v-model:open="modalOpen"
      title="纸质材料核对"
      :confirm-loading="submitting"
      ok-text="提交核对"
      @ok="submitCheck"
    >
      <a-form layout="vertical">
        <a-form-item label="核对结果" required>
          <a-radio-group v-model:value="checkForm.checkResult">
            <a-radio value="MATCH">一致，归档</a-radio>
            <a-radio value="MISMATCH">不一致，退回补正</a-radio>
          </a-radio-group>
        </a-form-item>
        <a-form-item v-if="checkForm.checkResult === 'MISMATCH'" label="补正意见" required>
          <a-textarea v-model:value="checkForm.correctionNote" :rows="4" placeholder="请说明纸质材料与电子材料不一致之处" />
        </a-form-item>
      </a-form>
    </a-modal>
  </main>
</template>

<style scoped>
.page-alert {
  margin-bottom: 16px;
}
</style>