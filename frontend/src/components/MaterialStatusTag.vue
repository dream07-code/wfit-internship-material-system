<script setup lang="ts">
import { computed } from 'vue';
import { materialStatusText, materialStatusType } from '../utils/materialStatus';

const props = defineProps<{
  status: string;
}>();

const statusClass = computed(() => `status-${materialStatusType(props.status)}`);
</script>

<template>
  <span class="u-status-chip" :class="statusClass">
    <i aria-hidden="true"></i>
    {{ materialStatusText(status) }}
  </span>
</template>

<style scoped>
.u-status-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  min-height: 28px;
  padding: 0 11px;
  border: 1px solid currentColor;
  border-radius: 999px;
  font-size: 12px;
  font-weight: 800;
  letter-spacing: .02em;
  white-space: nowrap;
}

.u-status-chip i {
  width: 6px;
  height: 6px;
  border-radius: 50%;
  background: currentColor;
  box-shadow: 0 0 10px currentColor;
}

.status-default {
  color: #B8C9D8;
  background: rgba(184, 201, 216, .1);
}

.status-blue {
  color: #69E4FF;
  background: rgba(83, 227, 255, .11);
}

.status-red {
  color: #FF8B96;
  background: rgba(255, 101, 118, .11);
}

.status-orange {
  color: #FFB36B;
  background: rgba(255, 176, 92, .11);
}

.status-gold {
  color: #FFD37A;
  background: rgba(255, 211, 122, .11);
}

.status-green {
  color: #6EF2B8;
  background: rgba(101, 239, 182, .11);
}
</style>