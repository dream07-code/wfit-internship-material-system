<script setup lang="ts">
</script>

<template>
  <main class="page">
    <h1>系统管理</h1>
    <p>学校管理员可在此进入组织、批次、材料配置、成绩与统计等管理模块。</p>
    <div class="cards">
      <el-card shadow="never">
        <template #header>组织与用户</template>
        <p>管理学校、学院、专业、班级以及四类角色账号。</p>
      </el-card>
      <el-card shadow="never">
        <template #header>实习批次</template>
        <p>配置实习时间窗口、逾期补交和学院范围。</p>
      </el-card>
      <el-card shadow="never">
        <template #header>材料与审核</template>
        <p>维护 7 类材料规则并查看全校审核进度。</p>
      </el-card>
    </div>
  </main>
</template>

<style scoped>
.page {
  padding: 24px;
  max-width: 1100px;
  margin: 0 auto;
}

.page h1 {
  margin-top: 0;
  font-size: 22px;
}

.cards {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(260px, 1fr));
  gap: 16px;
  margin-top: 24px;
}
</style>
