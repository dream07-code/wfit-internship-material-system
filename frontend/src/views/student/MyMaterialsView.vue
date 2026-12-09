<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { materialsApi, PageResult, SubmissionItem } from '../../api/materials';
import MaterialStatusTag from '../../components/MaterialStatusTag.vue';
import { materialTypeName } from '../../utils/materialStatus';
import { useNoticeStore } from '../../stores/notice';

const router = useRouter();
const noticeStore = useNoticeStore();
const page = ref<PageResult<SubmissionItem>>({
  items: [],
  total: 0,
  page: 1,
  pageSize: 20,
});
const loading = ref(false);

const columns = [
  { title: '材料类型', dataIndex: 'materialCode', width: 180 },
  { title: '状态', dataIndex: 'status', width: 140 },
  { title: '版本', dataIndex: 'currentVersionNo', width: 80 },
  { title: '最近提交', dataIndex: 'submittedAt', width: 190 },
  { title: '操作', key: 'action', width: 120 },
];

async function load() {
  loading.value = true;
  try {
    page.value = await materialsApi.listSubmissions(1, 20);
    await noticeStore.fetch();
  } finally {
    loading.value = false;
  }
}

function editable(status: string): boolean {
  return ['DRAFT', 'RETURNED_BY_TEACHER', 'RETURNED_BY_COLLEGE'].includes(status);
}

function formatDateTime(value: string): string {
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? value
    : date.toLocaleString('zh-CN', { hour12: false });
}

onMounted(load);
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">我的实习材料</h1>
        <p class="page-subtitle">查看材料状态、退回意见和历史版本</p>
      </div>
      <div class="toolbar-actions">
        <a-button type="primary" @click="router.push('/student/materials/new')">
          新建材料
        </a-button>
      </div>
    </div>

    <div class="content-card">
      <a-table
        :columns="columns"
        :data-source="page.items"
        :loading="loading"
        row-key="id"
        :pagination="false"
        scroll-x="720"
      >
        <template #bodyCell="{ column, record }">
          <template v-if="column.key === 'action'">
            <a-button
              v-if="editable(record.status)"
              type="link"
              size="small"
              @click="router.push(`/student/materials/${record.id}/edit`)"
            >
              编辑
            </a-button>
            <span v-else class="page-subtitle">只读</span>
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
        description="暂无材料记录"
        class="empty-state"
      />
    </div>

    <div class="content-card notice-panel">
      <div class="toolbar">
        <div>
          <h2 class="section-title">最新通知</h2>
          <p class="page-subtitle">退回、截止提醒和审核进度</p>
        </div>
        <a-button type="text" @click="noticeStore.fetch()">刷新</a-button>
      </div>

      <a-empty v-if="!noticeStore.items.length" description="暂无通知" />

      <a-timeline v-else>
        <a-timeline-item
          v-for="notice in noticeStore.items.slice(0, 5)"
          :key="notice.id"
          color="blue"
          :label="formatDateTime(notice.createTime)"
        >
          <div class="notice-item">
            <strong>{{ notice.title }}</strong>
            <p>{{ notice.content }}</p>
          </div>
        </a-timeline-item>
      </a-timeline>
    </div>
  </main>
</template>

<style scoped>
.empty-state {
  margin-top: 20px;
}

.notice-panel {
  margin-top: 16px;
}

.section-title {
  margin: 0;
  font-size: 16px;
  font-weight: 650;
}

.notice-item strong {
  color: #262626;
}

.notice-item p {
  margin: 4px 0 0;
  color: #8c8c8c;
  font-size: 13px;
}
</style>
