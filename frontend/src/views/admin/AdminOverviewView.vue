<script setup lang="ts">
import { ref } from 'vue';
import UGlassCard from '../../components/uiverse/UGlassCard.vue';
import UGradientButton from '../../components/uiverse/UGradientButton.vue';
import USwitch from '../../components/uiverse/USwitch.vue';

const liveRefresh = ref(true);

const modules = [
  {
    title: '组织与用户',
    description: '管理学校、学院、专业、班级以及四类角色账号。',
    code: 'ORG / USER',
    tone: 'cyan' as const,
    accent: '#5DE5FF',
  },
  {
    title: '实习批次',
    description: '配置实习时间窗口、逾期补交和学院适用范围。',
    code: 'BATCH',
    tone: 'gold' as const,
    accent: '#FFD37A',
  },
  {
    title: '材料与审核',
    description: '维护 7 类材料规则并查看全校审核进度。',
    code: 'MATERIAL',
    tone: 'neutral' as const,
    accent: '#7FA8FF',
  },
  {
    title: '统计与归档',
    description: '查看提交率、归档进度和全校数据报表。',
    code: 'REPORT',
    tone: 'gold' as const,
    accent: '#FFB36B',
  },
];

const summary = [
  { value: '1,286', label: '学生总数', hint: '+48 本月新增' },
  { value: '92.4%', label: '材料提交率', hint: '目标 95%' },
  { value: '846', label: '已归档材料', hint: '归档链路正常' },
  { value: '96.8%', label: '成绩完成率', hint: '锁定规则已启用' },
];
</script>

<template>
  <main class="page-container admin-page">
    <div class="toolbar admin-toolbar">
      <div>
        <div class="section-kicker">GLOBAL OPERATIONS / 2026</div>
        <h1 class="page-title">系统管理</h1>
        <p class="page-subtitle">学校管理员的全局配置与数据入口</p>
      </div>
      <UGradientButton>导出全局报表</UGradientButton>
    </div>

    <div class="module-grid">
      <UGlassCard
        v-for="module in modules"
        :key="module.code"
        :tone="module.tone"
        class="module-card"
        :style="{ '--module-accent': module.accent }"
      >
        <div class="module-top">
          <div class="module-code">{{ module.code }}</div>
          <span class="module-orbit" aria-hidden="true"></span>
        </div>
        <h2>{{ module.title }}</h2>
        <p>{{ module.description }}</p>
        <a-button type="link" class="module-link">进入模块 <span aria-hidden="true">→</span></a-button>
      </UGlassCard>
    </div>

    <UGlassCard tone="cyan" class="summary-card">
      <div class="summary-head">
        <div>
          <div class="section-kicker">LIVE SNAPSHOT</div>
          <h2>全校实习概览</h2>
          <p class="page-subtitle">数据来自当前批次的提交、审核与归档记录</p>
        </div>
        <div class="summary-actions">
          <USwitch
            v-model="liveRefresh"
            label="实时刷新"
            description="保持概览数据流动"
          />
          <a-button type="text">刷新数据</a-button>
        </div>
      </div>

      <div class="summary-grid">
        <div v-for="item in summary" :key="item.label" class="summary-item">
          <strong>{{ item.value }}</strong>
          <span>{{ item.label }}</span>
          <small>{{ item.hint }}</small>
        </div>
      </div>
    </UGlassCard>
  </main>
</template>

<style scoped>
.admin-page {
  position: relative;
}

.admin-page::after {
  content: '';
  position: absolute;
  inset: 88px 6% auto;
  height: 180px;
  pointer-events: none;
  background: radial-gradient(circle at 80% 20%, rgba(83, 227, 255, .13), transparent 36%);
  filter: blur(8px);
}

.admin-toolbar,
.module-grid,
.summary-card {
  position: relative;
  z-index: 1;
}

.section-kicker {
  margin-bottom: 8px;
  color: #65E4FF;
  font-size: 10px;
  font-weight: 850;
  letter-spacing: .18em;
}

.module-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 16px;
}

.module-card {
  min-height: 228px;
  padding: 20px;
  transition: transform 180ms ease, box-shadow 180ms ease;
}

.module-card:hover {
  transform: translateY(-5px);
  box-shadow:
    0 30px 86px rgba(0, 0, 0, .32),
    0 0 38px color-mix(in srgb, var(--module-accent) 22%, transparent),
    inset 0 1px 0 rgba(255, 255, 255, .14);
}

.module-top {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 12px;
}

.module-code {
  color: var(--module-accent);
  font-size: 11px;
  font-weight: 850;
  letter-spacing: .16em;
}

.module-orbit {
  width: 42px;
  height: 42px;
  border: 1px solid color-mix(in srgb, var(--module-accent) 42%, transparent);
  border-radius: 50%;
  background:
    radial-gradient(circle at 32% 28%, rgba(255, 255, 255, .24), transparent 20%),
    color-mix(in srgb, var(--module-accent) 14%, transparent);
  box-shadow: 0 0 22px color-mix(in srgb, var(--module-accent) 18%, transparent);
}

.module-card h2 {
  margin: 22px 0 9px;
  color: #F2FAFF;
  font-size: 19px;
  letter-spacing: -.03em;
}

.module-card p {
  min-height: 52px;
  margin: 0;
  color: #8FA9BF;
  font-size: 13px;
  line-height: 1.75;
}

.module-link {
  margin-top: 18px;
  padding: 0;
  color: var(--module-accent) !important;
  font-weight: 800;
}

.module-link span {
  display: inline-block;
  margin-left: 5px;
  transition: transform 160ms ease;
}

.module-link:hover span {
  transform: translateX(4px);
}

.summary-card {
  margin-top: 18px;
  padding: 22px;
}

.summary-head {
  display: flex;
  align-items: flex-start;
  justify-content: space-between;
  gap: 18px;
  margin-bottom: 18px;
}

.summary-head h2 {
  margin: 0;
  color: #F2FAFF;
  font-size: 20px;
  letter-spacing: -.03em;
}

.summary-actions {
  display: flex;
  align-items: center;
  gap: 16px;
  flex-wrap: wrap;
  justify-content: flex-end;
}

.summary-grid {
  display: grid;
  grid-template-columns: repeat(4, minmax(0, 1fr));
  gap: 14px;
}

.summary-item {
  position: relative;
  overflow: hidden;
  padding: 18px;
  border: 1px solid rgba(127, 207, 235, .16);
  border-radius: 17px;
  background:
    linear-gradient(145deg, rgba(255, 255, 255, .08), rgba(255, 255, 255, .025)),
    rgba(7, 23, 41, .56);
}

.summary-item::after {
  content: '';
  position: absolute;
  width: 110px;
  height: 110px;
  right: -55px;
  top: -55px;
  border-radius: 50%;
  background: radial-gradient(circle, rgba(83, 227, 255, .18), transparent 68%);
}

.summary-item strong {
  display: block;
  color: #F3FBFF;
  font-size: 30px;
  letter-spacing: -.04em;
}

.summary-item span {
  display: block;
  margin-top: 7px;
  color: #B9D3E3;
  font-size: 13px;
}

.summary-item small {
  display: block;
  margin-top: 9px;
  color: #69D8F2;
  font-size: 11px;
}

@media (max-width: 1120px) {
  .module-grid,
  .summary-grid {
    grid-template-columns: repeat(2, minmax(0, 1fr));
  }
}

@media (max-width: 680px) {
  .module-grid,
  .summary-grid {
    grid-template-columns: 1fr;
  }

  .summary-head {
    align-items: flex-start;
    flex-direction: column;
  }

  .summary-actions {
    width: 100%;
    justify-content: flex-start;
  }

  .module-card {
    min-height: 210px;
  }
}
</style>