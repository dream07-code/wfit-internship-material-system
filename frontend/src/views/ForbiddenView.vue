<script setup lang="ts">
import { useRouter } from 'vue-router';

const router = useRouter();
</script>

<template>
  <main class="forbidden-page">
    <a-result
      status="403"
      title="没有访问权限"
      sub-title="当前账号无法访问该页面"
    >
      <template #extra>
        <a-button type="primary" @click="router.push('/')">返回首页</a-button>
      </template>
    </a-result>
  </main>
</template>

<style scoped>
.forbidden-page {
  min-height: calc(100vh - 56px);
  display: grid;
  place-items: center;
  padding: 24px;
}
</style>
