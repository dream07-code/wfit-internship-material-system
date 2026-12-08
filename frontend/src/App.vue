<script setup lang="ts">
import { clearTokens } from './api/http';

function logout() {
  clearTokens();
  window.location.href = '/login';
}
</script>

<template>
  <div class="app">
    <header class="app-header">
      <div class="app-title">毕业生实习材料管理系统</div>
      <nav class="app-nav">
        <a href="/student/materials">我的材料</a>
        <a href="/teacher/materials/new">巡视记录</a>
        <a href="/teacher/audits">材料审核</a>
        <a href="/college/audits">学院复核</a>
        <el-button link type="primary" @click="logout">退出登录</el-button>
      </nav>
    </header>
    <router-view />
  </div>
</template>

<style scoped>
.app {
  min-height: 100vh;
  background: #f5f7fa;
}

.app-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 14px 24px;
  background: #fff;
  border-bottom: 1px solid #e4e7ed;
}

.app-title {
  font-size: 17px;
  font-weight: 600;
}

.app-nav {
  display: flex;
  align-items: center;
  gap: 18px;
}

.app-nav a {
  color: #606266;
  text-decoration: none;
}

.app-nav a:hover {
  color: #409eff;
}
</style>
