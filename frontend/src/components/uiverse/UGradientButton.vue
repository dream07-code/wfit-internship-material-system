<script setup lang="ts">
const props = withDefaults(defineProps<{
  type?: 'button' | 'submit' | 'reset';
  loading?: boolean;
  disabled?: boolean;
  block?: boolean;
}>(), {
  type: 'button',
  loading: false,
  disabled: false,
  block: false,
});

const emit = defineEmits<{
  (event: 'click', payload: MouseEvent): void;
}>();

function onClick(event: MouseEvent) {
  if (!props.loading && !props.disabled) {
    emit('click', event);
  }
}
</script>

<template>
  <button
    class="uiverse-gradient-button"
    :class="{ block }"
    :type="type"
    :disabled="disabled || loading"
    :aria-busy="loading"
    @click="onClick"
  >
    <span class="button-orbit" aria-hidden="true"></span>
    <span class="button-label">
      <slot />
    </span>
    <span v-if="loading" class="button-spinner" aria-hidden="true"></span>
  </button>
</template>

<style scoped>
.uiverse-gradient-button {
  position: relative;
  isolation: isolate;
  display: inline-flex;
  min-height: 44px;
  align-items: center;
  justify-content: center;
  gap: 10px;
  overflow: hidden;
  padding: 0 22px;
  border: 1px solid rgba(146, 236, 255, .55);
  border-radius: 999px;
  color: #041321;
  background:
    linear-gradient(120deg, #CFF8FF 0%, #5DE5FF 42%, #FFE6A1 100%);
  box-shadow:
    0 12px 30px rgba(25, 207, 255, .2),
    inset 0 1px 0 rgba(255, 255, 255, .72);
  cursor: pointer;
  font-weight: 800;
  letter-spacing: .04em;
  transition:
    transform 180ms ease,
    box-shadow 180ms ease,
    filter 180ms ease;
}

.uiverse-gradient-button:hover:not(:disabled) {
  transform: translateY(-2px) scale(1.01);
  box-shadow:
    0 18px 38px rgba(25, 207, 255, .32),
    0 0 28px rgba(255, 210, 98, .18),
    inset 0 1px 0 rgba(255, 255, 255, .8);
  filter: saturate(1.08);
}

.uiverse-gradient-button:active:not(:disabled) {
  transform: translateY(1px) scale(.99);
}

.uiverse-gradient-button:focus-visible {
  outline: 3px solid #FFFFFF;
  outline-offset: 3px;
}

.uiverse-gradient-button:disabled {
  opacity: .58;
  cursor: not-allowed;
  filter: grayscale(.2);
}

.block {
  display: flex;
  width: 100%;
}

.button-label {
  position: relative;
  z-index: 1;
}

.button-orbit {
  position: absolute;
  width: 78px;
  height: 78px;
  right: -28px;
  top: -30px;
  border: 1px solid rgba(255, 255, 255, .55);
  border-radius: 50%;
  opacity: .45;
}

.button-spinner {
  width: 15px;
  height: 15px;
  border: 2px solid rgba(4, 19, 33, .28);
  border-top-color: #041321;
  border-radius: 50%;
  animation: uiverse-spin 720ms linear infinite;
}

@keyframes uiverse-spin {
  to { transform: rotate(360deg); }
}

@media (prefers-reduced-motion: reduce) {
  .uiverse-gradient-button,
  .button-spinner {
    animation: none;
    transition: none;
  }
}
</style>