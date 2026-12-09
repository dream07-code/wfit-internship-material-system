<script setup lang="ts">
import { computed, onMounted, ref } from 'vue';
import {
  adminApi,
  buildReportSummary,
  ReportSummary,
} from '../../api/admin';
import { SubmissionItem } from '../../api/materials';
import MaterialStatusTag from '../../components/MaterialStatusTag.vue';

const report = ref<ReportSummary>(buildReportSummary(0, 0, 0, []));
const submissions = ref<SubmissionItem[]>([]);
const loading = ref(false);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');

const archivedSubmissions = computed(() => submissions.value.filter(item => item.status === 'ARCHIVED'));

async function load() {
  loading.value = true;
  try {
    const [users, batches, types, submissionPage] = await Promise.all([
      adminApi.listUsers(1, 1),
      adminApi.listBatches(1, 1),
      adminApi.listMaterialTypes(1, 1),
      adminApi.listAllSubmissions(),
    ]);
    submissions.value = submissionPage.items;
    report.value = buildReportSummary(users.total, batches.total, types.total, submissionPage.items);
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '加载统计失败';
  } finally {
    loading.value = false;
  }
}

function exportCsv() {
  const rows = [
    ['指标', '数值'],
    ['用户总数', report.value.users],
    ['批次总数', report.value.batches],
    ['材料类型数', report.value.materialTypes],
    ['提交总数', report.value.submissions],
    ['待审核', report.value.pending],
    ['已退回', report.value.returned],
    ['已归档', report.value.archived],
  ];
  for (const [status, count] of Object.entries(report.value.statusCounts)) {
    rows.push([`状态：${status}`, count]);
  }
  const csv = rows.map(row => row.map(value => `"${String(value).replace(/"/g, '""')}"`).join(',')).join('\n');
  const blob = new Blob([`\uFEFF${csv}`], { type: 'text/csv;charset=utf-8' });
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = `实习统计报表-${new Date().toISOString().slice(0, 10)}.csv`;
  link.click();
  URL.revokeObjectURL(url);
  messageType.value = 'success';
  message.value = '统计报表已导出';
}

onMounted(load);
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">统计与归档</h1>
        <p class="page-subtitle">查看全校提交、审核、退回和归档进度。</p>
      </div>
      <a-button type="primary" :loading="loading" @click="exportCsv">导出统计报表</a-button>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <div class="report-grid">
      <div class="content-card metric-card">
        <strong>{{ report.users }}</strong>
        <span>用户总数</span>
      </div>
      <div class="content-card metric-card">
        <strong>{{ report.batches }}</strong>
        <span>实习批次</span>
      </div>
      <div class="content-card metric-card">
        <strong>{{ report.materialTypes }}</strong>
        <span>材料类型</span>
      </div>
      <div class="content-card metric-card">
        <strong>{{ report.submissions }}</strong>
        <span>提交总数</span>
      </div>
    </div>

    <div class="content-card">
      <h2 class="section-title">审核进度</h2>
      <div class="progress-grid">
        <div class="progress-item">
          <span>待审核</span>
          <strong>{{ report.pending }}</strong>
        </div>
        <div class="progress-item">
          <span>已退回</span>
          <strong>{{ report.returned }}</strong>
        </div>
        <div class="progress-item">
          <span>已归档</span>
          <strong>{{ report.archived }}</strong>
        </div>
      </div>
    </div>

    <div class="content-card">
      <h2 class="section-title">已归档材料</h2>
      <a-table
        :columns="[
          { title: '批次', dataIndex: 'batchCode', width: 130 },
          { title: '材料类型', dataIndex: 'materialCode', width: 180 },
          { title: '状态', dataIndex: 'status', width: 130 },
          { title: '版本', dataIndex: 'currentVersionNo', width: 80 },
          { title: '提交时间', dataIndex: 'submittedAt', width: 180 },
        ]"
        :data-source="archivedSubmissions"
        :loading="loading"
        row-key="id"
        :pagination="false"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.dataIndex === 'status'">
            <MaterialStatusTag :status="record.status" />
          </template>
        </template>
      </a-table>
      <a-empty v-if="!loading && !archivedSubmissions.length" description="暂无已归档材料" />
    </div>
  </main>
</template>

<style scoped>
.page-alert {
  margin-bottom: 16px;
}

.report-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}

.metric-card {
  min-height: 110px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 8px;
}

.metric-card strong {
  color: #1E3A5F;
  font-size: 32px;
}

.metric-card span {
  color: #8c8c8c;
  font-size: 12px;
}

.progress-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
}

.progress-item {
  padding: 18px;
  border: 1px solid var(--ant-border);
  border-radius: 10px;
  background: #fafafa;
}

.progress-item span {
  display: block;
  color: #8c8c8c;
  font-size: 12px;
}

.progress-item strong {
  display: block;
  margin-top: 8px;
  color: #1E3A5F;
  font-size: 28px;
}

@media (max-width: 700px) {
  .report-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .progress-grid {
    grid-template-columns: 1fr;
  }
}
</style>