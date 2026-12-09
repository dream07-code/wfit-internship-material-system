<script setup lang="ts">
const props = withDefaults(defineProps<{
  modelValue: boolean;
  label: string;
  description?: string;
  disabled?: boolean;
}>(), {
  description: '',
  disabled: false,
});

const emit = defineEmits<{
  (event: 'update:modelValue', value: boolean): void;
}>();

function toggle() {
  if (!props.disabled) {
    emit('update:modelValue', !props.modelValue);
  }
}
</script>

<template>
  <div class="uiverse-switch-row">
    <button
      class="uiverse-switch"
      type="button"
      role="switch"
      :aria-checked="modelValue"
      :aria-label="label"
      :disabled="disabled"
      @click="toggle"
    >
      <span class="switch-track" aria-hidden="true"></span>
      <span class="switch-thumb" aria-hidden="true"></span>
    </button>
    <div class="switch-copy">
      <strong>{{ label }}</strong>
      <span v-if="description">{{ description }}</span>
    </div>
  </div>
</template>

<style scoped>
.uiverse-switch-row {
  display: inline-flex;
  align-items: center;
  gap: 12px;
  color: #DCEEFF;
}

.uiverse-switch {
  position: relative;
  width: 58px;
  height: 44px;
  padding: 0;
  border: 1px solid rgba(122, 190, 216, .4);
  border-radius: 999px;
  background: rgba(255, 255, 255, .09);
  cursor: pointer;
  transition: background 180ms ease, border-color 180ms ease, box-shadow 180ms ease;
}

.uiverse-switch:focus-visible {
  outline: 3px solid #FFFFFF;
  outline-offset: 3px;
}

.uiverse-switch[aria-checked='true'] {
  border-color: rgba(83, 227, 255, .72);
  background: rgba(83, 227, 255, .22);
  box-shadow: 0 0 18px rgba(83, 227, 255, .22);
}

.uiverse-switch:disabled {
  opacity: .55;
  cursor: not-allowed;
}

.switch-track {
  position: absolute;
  inset: 6px 0;
  border-radius: 999px;
  background: linear-gradient(135deg, rgba(4, 19, 33, .3), rgba(255, 255, 255, .12));
}

.switch-thumb {
  position: absolute;
  top: 10px;
  left: 6px;
  width: 24px;
  height: 24px;
  border-radius: 50%;
  background: linear-gradient(145deg, #FFFFFF, #BEEFFF);
  box-shadow: 0 6px 12px rgba(0, 0, 0, .28);
  transition: transform 220ms cubic-bezier(.2, .8, .2, 1);
}

.uiverse-switch[aria-checked='true'] .switch-thumb {
  transform: translateX(24px);
  background: linear-gradient(145deg, #FFFFFF, #FFE5A4);
}

.switch-copy {
  display: flex;
  flex-direction: column;
  line-height: 1.35;
}

.switch-copy strong {
  font-size: 13px;
}

.switch-copy span {
  color: #8CA9BF;
  font-size: 12px;
}
</style>