<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { advancedApi, downloadBlob, ReportSummary } from '../api/advanced';
import MaterialStatusTag from '../components/MaterialStatusTag.vue';

const summary = ref<ReportSummary>({
  users: 0,
  batches: 0,
  materialTypes: 0,
  submissions: 0,
  archived: 0,
  pending: 0,
  returned: 0,
  publishedScores: 0,
  selectedAwards: 0,
  statusCounts: {},
});
const loading = ref(false);
const message = ref('');
const messageType = ref<'success' | 'error'>('success');

async function load() {
  loading.value = true;
  try {
    summary.value = await advancedApi.reportSummary();
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '加载报表数据失败';
  } finally {
    loading.value = false;
  }
}

async function exportReport(type: 'summary' | 'submissions' | 'scores' | 'awards') {
  try {
    const blob = await advancedApi.exportReport(type);
    downloadBlob(blob, `wfit-${type}-${new Date().toISOString().slice(0, 10)}.xlsx`);
    messageType.value = 'success';
    message.value = '报表已导出';
  } catch (error) {
    messageType.value = 'error';
    message.value = error instanceof Error ? error.message : '导出报表失败';
  }
}

onMounted(load);
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">统计与归档报表</h1>
        <p class="page-subtitle">查看全校统计并导出标准 XLSX 报表。</p>
      </div>
      <div class="toolbar-actions">
        <a-button :loading="loading" @click="exportReport('summary')">导出汇总</a-button>
        <a-button :loading="loading" @click="exportReport('submissions')">导出材料</a-button>
        <a-button :loading="loading" @click="exportReport('scores')">导出成绩</a-button>
        <a-button :loading="loading" @click="exportReport('awards')">导出评优</a-button>
      </div>
    </div>

    <a-alert v-if="message" :type="messageType" :message="message" show-icon class="page-alert" />

    <div class="report-grid">
      <div class="content-card metric-card"><strong>{{ summary.users }}</strong><span>用户总数</span></div>
      <div class="content-card metric-card"><strong>{{ summary.batches }}</strong><span>实习批次</span></div>
      <div class="content-card metric-card"><strong>{{ summary.materialTypes }}</strong><span>材料类型</span></div>
      <div class="content-card metric-card"><strong>{{ summary.submissions }}</strong><span>提交总数</span></div>
      <div class="content-card metric-card"><strong>{{ summary.pending }}</strong><span>待审核</span></div>
      <div class="content-card metric-card"><strong>{{ summary.returned }}</strong><span>已退回</span></div>
      <div class="content-card metric-card"><strong>{{ summary.archived }}</strong><span>已归档</span></div>
      <div class="content-card metric-card"><strong>{{ summary.publishedScores }}</strong><span>已发布成绩</span></div>
      <div class="content-card metric-card"><strong>{{ summary.selectedAwards }}</strong><span>已入选评优</span></div>
    </div>

    <div class="content-card">
      <h2 class="section-title">材料状态分布</h2>
      <div class="status-bars">
        <div v-for="[status, count] in Object.entries(summary.statusCounts)" :key="status" class="status-bar-row">
          <span>{{ status }}</span>
          <div class="status-bar-track">
            <div class="status-bar-fill" :style="{ width: `${Math.min(100, count * 10)}%` }"></div>
          </div>
          <strong>{{ count }}</strong>
        </div>
        <a-empty v-if="!Object.keys(summary.statusCounts).length" description="暂无提交记录" />
      </div>
    </div>

    <div class="content-card">
      <h2 class="section-title">报表说明</h2>
      <p class="page-subtitle">
        汇总报表包含用户、批次、材料、提交、成绩和评优统计；材料报表包含批次、学生、材料状态和归档编号；
        成绩报表包含分项成绩、等级和各级审核状态；评优报表包含申报、排名、公示和最终结果。
      </p>
    </div>
  </main>
</template>

<style scoped>
.page-alert {
  margin-bottom: 16px;
}

.report-grid {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 14px;
  margin-bottom: 16px;
}

.metric-card {
  min-height: 100px;
  display: flex;
  flex-direction: column;
  justify-content: center;
  gap: 7px;
}

.metric-card strong {
  color: #1E3A5F;
  font-size: 30px;
}

.metric-card span {
  color: #8c8c8c;
  font-size: 12px;
}

.status-bars {
  display: grid;
  gap: 10px;
}

.status-bar-row {
  display: grid;
  grid-template-columns: 200px 1fr 50px;
  align-items: center;
  gap: 12px;
  font-size: 12px;
}

.status-bar-track {
  height: 10px;
  overflow: hidden;
  border-radius: 999px;
  background: #f0f0f0;
}

.status-bar-fill {
  height: 100%;
  border-radius: inherit;
  background: linear-gradient(90deg, #1E3A5F, #4A90E2);
}

@media (max-width: 760px) {
  .report-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }

  .status-bar-row {
    grid-template-columns: 110px 1fr 40px;
  }
}
</style>