<script setup lang="ts">
</script>

<template>
  <main class="forbidden">
    <el-result icon="warning" title="没有访问权限" sub-title="当前账号无法访问该页面">
      <template #extra>
        <el-button type="primary" @click="$router.push('/')">返回首页</el-button>
      </template>
    </el-result>
  </main>
</template>

<style scoped>
.forbidden {
  min-height: 60vh;
  display: grid;
  place-items: center;
}
</style>
