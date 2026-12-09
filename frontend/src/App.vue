<script setup lang="ts">
import { computed } from 'vue';
import zhCN from 'ant-design-vue/es/locale/zh_CN';
import schoolLogo from './assets/wfit-logo.png';
import { useRoute, useRouter } from 'vue-router';
import { clearTokens } from './api/http';
import { useAuthStore } from './stores/auth';

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();

const activeKey = computed(() => {
  if (route.path.startsWith('/student/materials')) return 'student-materials';
  if (route.path.startsWith('/teacher/materials')) return 'teacher-patrol';
  if (route.path.startsWith('/teacher/audits')) return 'teacher-audits';
  if (route.path.startsWith('/college/audits')) return 'college-audits';
  if (route.path.startsWith('/admin/overview')) return 'admin-overview';
  return '';
});

function logout() {
  auth.logout();
  clearTokens();
  router.push('/login');
}
</script>

<template>
  <a-config-provider :locale="zhCN">
  <a-layout class="app-shell">
    <a-layout-header class="app-header">
      <div class="header-brand">
        <img
          class="school-logo"
          :src="schoolLogo"
          alt="潍坊理工学院校徽"
        />
        <div class="brand-copy">
          <strong>毕业生实习材料管理系统</strong>
          <span>毕业生实习全流程管理</span>
        </div>
      </div>

      <a-menu
        :selected-keys="[activeKey]"
        mode="horizontal"
        theme="dark"
        class="header-menu"
      >
        <a-menu-item key="student-materials" @click="router.push('/student/materials')">
          我的材料
        </a-menu-item>
        <a-menu-item key="teacher-patrol" @click="router.push('/teacher/materials/new')">
          巡视记录
        </a-menu-item>
        <a-menu-item key="teacher-audits" @click="router.push('/teacher/audits')">
          材料审核
        </a-menu-item>
        <a-menu-item key="college-audits" @click="router.push('/college/audits')">
          学院复核
        </a-menu-item>
        <a-menu-item key="admin-overview" @click="router.push('/admin/overview')">
          系统管理
        </a-menu-item>
      </a-menu>

      <a-button type="text" class="logout-button" @click="logout">退出登录</a-button>
    </a-layout-header>

    <a-layout-content class="app-content">
      <router-view />
    </a-layout-content>
  </a-layout>
  </a-config-provider>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  background: #f5f5f5;
}

.app-header {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  align-items: center;
  gap: 20px;
  height: 56px;
  line-height: 56px;
  padding: 0 24px;
  background: #001529;
}

.header-brand {
  display: flex;
  align-items: center;
  gap: 10px;
  min-width: 250px;
}

.school-logo {
  display: block;
  width: 168px;
  height: 42px;
  object-fit: contain;
  padding: 4px 8px;
  border-radius: 6px;
  background: #fff;
}

.brand-copy {
  display: flex;
  flex-direction: column;
  line-height: 1.2;
}

.brand-copy strong {
  color: #fff;
  font-size: 15px;
  font-weight: 650;
}

.brand-copy span {
  color: #8ba3bd;
  font-size: 11px;
}

.header-menu {
  flex: 1;
  min-width: 0;
  background: transparent;
  border-bottom: none !important;
}

.header-menu :deep(.ant-menu-item),
.header-menu :deep(.ant-menu-submenu-title) {
  margin-top: 0 !important;
}

.logout-button {
  color: #b7c4d6 !important;
}

.app-content {
  min-height: calc(100vh - 56px);
}

@media (max-width: 900px) {
  .app-header {
    height: auto;
    line-height: normal;
    flex-wrap: wrap;
    padding: 10px 12px;
    gap: 8px;
  }

  .header-brand {
    min-width: 0;
    width: 100%;
  }

  .header-menu {
    width: 100%;
    overflow-x: auto;
  }

  .logout-button {
    position: absolute;
    right: 12px;
    top: 10px;
  }
}
</style>
