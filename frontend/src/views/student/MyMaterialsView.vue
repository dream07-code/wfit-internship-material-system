<script setup lang="ts">
import { onMounted, ref } from 'vue';
import { useRouter } from 'vue-router';
import { materialsApi, PageResult, SubmissionItem } from '../../api/materials';
import MaterialStatusTag from '../../components/MaterialStatusTag.vue';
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

onMounted(load);
</script>

<template>
  <main class="page">
    <div class="page-header">
      <h1>我的实习材料</h1>
      <el-button type="primary" @click="router.push('/student/materials/new')">
        新建材料
      </el-button>
    </div>

    <el-table v-loading="loading" :data="page.items" border>
      <el-table-column prop="materialCode" label="材料类型" min-width="160" />
      <el-table-column label="状态" width="140">
        <template #default="{ row }">
          <MaterialStatusTag :status="row.status" />
        </template>
      </el-table-column>
      <el-table-column prop="currentVersionNo" label="版本" width="80" />
      <el-table-column prop="submittedAt" label="最近提交" min-width="170" />
      <el-table-column label="操作" width="120">
        <template #default="{ row }">
          <el-button
            v-if="editable(row.status)"
            link
            type="primary"
            @click="router.push(`/student/materials/${row.id}/edit`)"
          >
            编辑
          </el-button>
        </template>
      </el-table-column>
    </el-table>

    <section class="notice-panel">
      <h2>最新通知</h2>
      <el-empty v-if="!noticeStore.items.length" description="暂无通知" />
      <el-timeline v-else>
        <el-timeline-item
          v-for="notice in noticeStore.items.slice(0, 5)"
          :key="notice.id"
          :timestamp="notice.createTime"
          placement="top"
        >
          <el-card shadow="never">
            <div class="notice-title">{{ notice.title }}</div>
            <div class="notice-content">{{ notice.content }}</div>
          </el-card>
        </el-timeline-item>
      </el-timeline>
    </section>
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

.notice-panel {
  margin-top: 28px;
}

.notice-panel h2 {
  font-size: 17px;
}

.notice-title {
  font-weight: 600;
}

.notice-content {
  color: #606266;
  margin-top: 4px;
}
</style>
