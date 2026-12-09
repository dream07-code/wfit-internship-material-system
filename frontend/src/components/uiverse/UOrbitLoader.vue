<script setup lang="ts">
withDefaults(defineProps<{
  label?: string;
}>(), {
  label: '加载中',
});
</script>

<template>
  <div class="uiverse-orbit-loader" role="status" aria-live="polite">
    <span class="orbit" aria-hidden="true"></span>
    <span class="orbit-label">{{ label }}</span>
  </div>
</template>

<style scoped>
.uiverse-orbit-loader {
  display: inline-flex;
  align-items: center;
  gap: 10px;
  color: #BEEFFF;
  font-size: 12px;
  letter-spacing: .08em;
}

.orbit-label {
  white-space: nowrap;
}

.orbit {
  position: relative;
  width: 24px;
  height: 24px;
  border: 2px solid rgba(83, 227, 255, .24);
  border-top-color: #5DE5FF;
  border-right-color: #FFE6A1;
  border-radius: 50%;
  animation: uiverse-orbit 900ms linear infinite;
}

.orbit::after {
  content: '';
  position: absolute;
  width: 6px;
  height: 6px;
  top: -3px;
  left: 8px;
  border-radius: 50%;
  background: #FFE6A1;
  box-shadow: 0 0 12px rgba(255, 220, 136, .8);
}

@keyframes uiverse-orbit {
  to { transform: rotate(360deg); }
}

@media (prefers-reduced-motion: reduce) {
  .orbit {
    animation: none;
  }
}
</style>