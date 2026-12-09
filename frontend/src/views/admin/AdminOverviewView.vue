<script setup lang="ts">
import { ref } from 'vue';
import { useRouter } from 'vue-router';

const router = useRouter();
const liveRefresh = ref(true);
const modules = [
  {
    title: '组织与用户',
    description: '管理学校、学院、专业、班级以及四类角色账号。',
    code: 'ORG / USER',
    slug: 'organization',
    color: '#E9EEF5',
  },
  {
    title: '实习批次',
    description: '配置实习时间窗口、逾期补交和学院适用范围。',
    code: 'BATCH',
    slug: 'batches',
    color: '#F5E8C8',
  },
  {
    title: '材料与审核',
    description: '维护 7 类材料规则并查看全校审核进度。',
    code: 'MATERIAL',
    slug: 'materials',
    color: '#FFF7E6',
  },
  {
    title: '统计与归档',
    description: '查看提交率、归档进度和全校数据报表。',
    code: 'REPORT',
    slug: 'reports',
    color: '#F1E8D8',
  },
];
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <h1 class="page-title">系统管理</h1>
        <p class="page-subtitle">学校管理员的全局配置与数据入口</p>
      </div>
      <a-button type="primary">导出全局报表</a-button>
    </div>

    <a-row :gutter="[16, 16]">
      <a-col v-for="module in modules" :key="module.code" :xs="24" :sm="12" :xl="6">
        <div class="content-card module-card" :style="{ background: module.color }">
          <div class="module-code">{{ module.code }}</div>
          <h2>{{ module.title }}</h2>
          <p>{{ module.description }}</p>
          <a-button type="link" @click="router.push(`/admin/modules/${module.slug}`)">进入模块 →</a-button>
        </div>
      </a-col>
    </a-row>

    <div class="content-card summary-card">
      <div class="summary-head">
        <div>
          <h2>全校实习概览</h2>
          <p class="page-subtitle">数据来自当前批次的提交、审核与归档记录</p>
        </div>
        <a-button type="text">刷新数据</a-button>
      </div>

      <a-row :gutter="[16, 16]">
        <a-col :xs="12" :xl="6"><div class="summary-number">1,286<small>学生总数</small></div></a-col>
        <a-col :xs="12" :xl="6"><div class="summary-number">92.4%<small>材料提交率</small></div></a-col>
        <a-col :xs="12" :xl="6"><div class="summary-number">846<small>已归档材料</small></div></a-col>
        <a-col :xs="12" :xl="6"><div class="summary-number">96.8%<small>成绩完成率</small></div></a-col>
      </a-row>
    </div>
  </main>
</template>

<style scoped>
.module-card {
  min-height: 190px;
  transition: transform .18s ease, box-shadow .18s ease;
}

.module-card:hover {
  transform: translateY(-2px);
  box-shadow: 0 10px 24px rgba(0, 0, 0, .08);
}

.module-code {
  color: #8c8c8c;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: .12em;
}

.module-card h2 {
  margin: 18px 0 8px;
  font-size: 18px;
  font-weight: 650;
}

.module-card p {
  min-height: 44px;
  margin: 0;
  color: #595959;
  font-size: 13px;
  line-height: 1.7;
}

.summary-card {
  margin-top: 16px;
}

.summary-head {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16px;
  margin-bottom: 18px;
}

.summary-head h2 {
  margin: 0;
  font-size: 18px;
  font-weight: 650;
}

.summary-number {
  padding: 18px;
  background: #fafafa;
  border: 1px solid #f0f0f0;
  border-radius: 8px;
  font-size: 28px;
  font-weight: 650;
  color: #1E3A5F;
}

.summary-number small {
  display: block;
  margin-top: 6px;
  color: #8c8c8c;
  font-size: 12px;
  font-weight: 400;
}
</style>
