<script setup lang="ts">
import { computed } from 'vue';
import { useRoute, useRouter } from 'vue-router';

const route = useRoute();
const router = useRouter();

const moduleConfigs: Record<string, { code: string; title: string; description: string; points: string[] }> = {
  organization: {
    code: 'ORG / USER',
    title: '组织与用户',
    description: '维护学校、学院、专业、班级和四类角色账号。',
    points: ['组织架构', '用户与角色', '数据权限'],
  },
  batches: {
    code: 'BATCH',
    title: '实习批次',
    description: '配置实习时间窗口、逾期补交和学院适用范围。',
    points: ['批次时间窗', '学生范围', '逾期规则'],
  },
  materials: {
    code: 'MATERIAL',
    title: '材料与审核',
    description: '维护材料规则并查看全校提交、审核和纸质核对进度。',
    points: ['材料配置', '审核链路', '归档进度'],
  },
  reports: {
    code: 'REPORT',
    title: '统计与归档',
    description: '查看提交率、归档进度和全校数据报表。',
    points: ['统计报表', '归档编号', '导出任务'],
  },
};

const moduleConfig = computed(() => {
  const slug = String(route.params.module ?? '');
  return moduleConfigs[slug] ?? {
    code: 'MODULE',
    title: '模块入口',
    description: '该模块入口已打开。',
    points: ['管理入口', '数据概览'],
  };
});
</script>

<template>
  <main class="page-container">
    <div class="toolbar">
      <div>
        <div class="module-kicker">{{ moduleConfig.code }}</div>
        <h1 class="page-title">{{ moduleConfig.title }}</h1>
        <p class="page-subtitle">{{ moduleConfig.description }}</p>
      </div>
      <a-button type="primary" @click="router.push('/admin/overview')">返回系统管理</a-button>
    </div>

    <div class="content-card module-entry">
      <a-result
        status="info"
        title="模块入口已打开"
        sub-title="当前已进入该管理模块，后续可在这里接入具体的管理表单、数据列表和审批操作。"
      >
        <template #extra>
          <div class="module-points">
            <span v-for="point in moduleConfig.points" :key="point">{{ point }}</span>
          </div>
        </template>
      </a-result>
    </div>
  </main>
</template>

<style scoped>
.module-kicker {
  margin-bottom: 8px;
  color: #8c8c8c;
  font-size: 11px;
  font-weight: 700;
  letter-spacing: .12em;
}

.module-entry {
  max-width: 860px;
  min-height: 360px;
  display: grid;
  place-items: center;
}

.module-points {
  display: flex;
  justify-content: center;
  flex-wrap: wrap;
  gap: 8px;
}

.module-points span {
  padding: 6px 10px;
  border: 1px solid #f0f0f0;
  border-radius: 999px;
  color: #595959;
  background: #fafafa;
  font-size: 12px;
}
</style>