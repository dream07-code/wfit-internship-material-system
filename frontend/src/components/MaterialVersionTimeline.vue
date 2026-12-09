<script setup lang="ts">
import { SubmissionVersion } from '../api/materials';

defineProps<{
  versions: SubmissionVersion[];
}>();
</script>

<template>
  <a-timeline v-if="versions.length" mode="left">
    <a-timeline-item
      v-for="version in versions"
      :key="version.id"
      color="blue"
      :label="version.submittedAt"
    >
      <div class="version-card">
        <div class="version-title">第 {{ version.versionNo }} 版 · {{ version.status }}</div>
        <div class="version-content">{{ version.contentJson }}</div>
        <div v-if="version.fileSnapshotJson !== '[]'" class="version-files">
          {{ version.fileSnapshotJson }}
        </div>
      </div>
    </a-timeline-item>
  </a-timeline>
  <a-empty v-else description="暂无历史版本" />
</template>

<style scoped>
.version-card {
  padding: 10px 12px;
  background: rgba(255, 255, 255, .065);
  border: 1px solid rgba(142, 203, 231, .16);
  border-radius: 14px;
}

.version-title {
  margin-bottom: 6px;
  color: #EAF6FF;
  font-weight: 600;
}

.version-content,
.version-files {
  color: #A7BED0;
  font-size: 13px;
  word-break: break-all;
}

.version-files {
  margin-top: 6px;
  color: #7793A8;
}
</style>
