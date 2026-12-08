<script setup lang="ts">
import { materialStatusText, materialStatusType } from '../utils/materialStatus';

defineProps<{
  status: string;
}>();
</script>

<template>
  <el-tag :type="materialStatusType(status)" effect="light">
    {{ materialStatusText(status) }}
  </el-tag>
</template>
