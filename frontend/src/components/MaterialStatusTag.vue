<script setup lang="ts">
import { materialStatusText, materialStatusType } from '../utils/materialStatus';

defineProps<{
  status: string;
}>();
</script>

<template>
  <a-tag class="status-cell" :color="materialStatusType(status)">
    {{ materialStatusText(status) }}
  </a-tag>
</template>
