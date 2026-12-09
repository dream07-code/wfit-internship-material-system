<script setup lang="ts">
withDefaults(defineProps<{
  tone?: 'cyan' | 'gold' | 'neutral';
  glow?: boolean;
}>(), {
  tone: 'neutral',
  glow: false,
});
</script>

<template>
  <section class="uiverse-glass-card" :class="[`tone-${tone}`, { glow }]">
    <div class="glass-sheen" aria-hidden="true"></div>
    <slot />
  </section>
</template>

<style scoped>
.uiverse-glass-card {
  position: relative;
  overflow: hidden;
  border: 1px solid rgba(148, 210, 235, .22);
  border-radius: 20px;
  background:
    linear-gradient(145deg, rgba(255, 255, 255, .12), rgba(255, 255, 255, .035)),
    rgba(8, 20, 37, .72);
  box-shadow:
    0 24px 70px rgba(0, 0, 0, .28),
    inset 0 1px 0 rgba(255, 255, 255, .12);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
}

.tone-cyan {
  border-color: rgba(79, 224, 255, .34);
  box-shadow:
    0 24px 70px rgba(0, 0, 0, .28),
    0 0 36px rgba(79, 224, 255, .12),
    inset 0 1px 0 rgba(255, 255, 255, .12);
}

.tone-gold {
  border-color: rgba(255, 202, 92, .34);
  box-shadow:
    0 24px 70px rgba(0, 0, 0, .28),
    0 0 34px rgba(255, 202, 92, .12),
    inset 0 1px 0 rgba(255, 255, 255, .12);
}

.glow {
  transform: translateY(-2px);
  box-shadow:
    0 28px 82px rgba(0, 0, 0, .32),
    0 0 44px rgba(79, 224, 255, .18),
    inset 0 1px 0 rgba(255, 255, 255, .15);
}

.glass-sheen {
  position: absolute;
  inset: 0;
  pointer-events: none;
  background:
    linear-gradient(115deg, transparent 0 36%, rgba(255, 255, 255, .11) 47%, transparent 58%),
    radial-gradient(circle at 90% 10%, rgba(79, 224, 255, .16), transparent 28%);
  transform: translateX(-80%);
  transition: transform 700ms cubic-bezier(.2, .8, .2, 1);
}

.uiverse-glass-card:hover .glass-sheen {
  transform: translateX(80%);
}

@media (prefers-reduced-motion: reduce) {
  .glass-sheen {
    display: none;
  }
}
</style>