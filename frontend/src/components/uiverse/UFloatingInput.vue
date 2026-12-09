<script setup lang="ts">
import { computed } from 'vue';

const props = withDefaults(defineProps<{
  label: string;
  modelValue: string;
  type?: string;
  placeholder?: string;
  autocomplete?: string;
  id?: string;
}>(), {
  type: 'text',
  placeholder: ' ',
  autocomplete: 'off',
  id: '',
});

const emit = defineEmits<{
  (event: 'update:modelValue', value: string): void;
}>();

const inputId = computed(() => props.id || `uiverse-input-${Math.random().toString(36).slice(2)}`);

function onInput(event: Event) {
  emit('update:modelValue', (event.target as HTMLInputElement).value);
}
</script>

<template>
  <label class="uiverse-floating-input" :for="inputId">
    <input
      :id="inputId"
      class="floating-field"
      :aria-label="label"
      :type="type"
      :value="modelValue"
      :placeholder="placeholder"
      :autocomplete="autocomplete"
      @input="onInput"
    />
    <span class="floating-label">{{ label }}</span>
    <span class="focus-line" aria-hidden="true"></span>
  </label>
</template>

<style scoped>
.uiverse-floating-input {
  position: relative;
  display: block;
  width: 100%;
  padding-top: 16px;
}

.floating-field {
  width: 100%;
  height: 54px;
  padding: 17px 18px 8px;
  border: 1px solid rgba(159, 203, 224, .32);
  border-radius: 15px;
  outline: none;
  color: #F5FBFF;
  background: rgba(255, 255, 255, .075);
  box-shadow: inset 0 1px 0 rgba(255, 255, 255, .08);
  transition: border-color 180ms ease, box-shadow 180ms ease, background 180ms ease;
}

.floating-field:focus {
  border-color: rgba(83, 227, 255, .78);
  background: rgba(79, 224, 255, .1);
  box-shadow:
    0 0 0 3px rgba(79, 224, 255, .16),
    inset 0 1px 0 rgba(255, 255, 255, .12);
}

.floating-label {
  position: absolute;
  left: 18px;
  top: 33px;
  color: #91A9BC;
  pointer-events: none;
  transform: translateY(-50%);
  transform-origin: left center;
  transition: all 180ms ease;
}

.floating-field:focus + .floating-label,
.floating-field:not(:placeholder-shown) + .floating-label {
  top: 18px;
  color: #68E7FF;
  font-size: 11px;
  font-weight: 800;
  letter-spacing: .12em;
  text-transform: uppercase;
}

.focus-line {
  position: absolute;
  left: 18px;
  right: 18px;
  bottom: 7px;
  height: 2px;
  border-radius: 999px;
  background: linear-gradient(90deg, #5DE5FF, #FFE6A1);
  transform: scaleX(0);
  transform-origin: left;
  transition: transform 180ms ease;
}

.floating-field:focus ~ .focus-line {
  transform: scaleX(1);
}
</style>