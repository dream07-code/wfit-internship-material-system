<script setup lang="ts">
import { SubmissionVersion } from '../api/materials';

defineProps<{
  versions: SubmissionVersion[];
}>();
</script>

<template>
  <el-timeline v-if="versions.length">
    <el-timeline-item
      v-for="version in versions"
      :key="version.id"
      :timestamp="version.submittedAt"
      placement="top"
    >
      <el-card shadow="never">
        <div class="version-title">第 {{ version.versionNo }} 版</div>
        <div class="version-content">{{ version.contentJson }}</div>
        <div class="version-files" v-if="version.fileSnapshotJson !== '[]'">
          {{ version.fileSnapshotJson }}
        </div>
      </el-card>
    </el-timeline-item>
  </el-timeline>
  <el-empty v-else description="暂无历史版本" />
</template>

<style scoped>
.version-title {
  font-weight: 600;
  margin-bottom: 8px;
}

.version-content,
.version-files {
  color: #606266;
  font-size: 14px;
  word-break: break-all;
}
</style>
