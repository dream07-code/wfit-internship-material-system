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

const isLoginRoute = computed(() => route.path === '/login');

const activeKey = computed(() => {
  if (route.path.startsWith('/student/materials')) return 'student-materials';
  if (route.path.startsWith('/teacher/materials')) return 'teacher-patrol';
  if (route.path.startsWith('/teacher/audits')) return 'teacher-audits';
  if (route.path.startsWith('/college/audits')) return 'college-audits';
  if (route.path.startsWith('/admin/overview')) return 'admin-overview';
  return '';
});

const menuItems = computed(() => {
  switch (auth.user?.primaryRole) {
    case 'STUDENT':
      return [{ key: 'student-materials', label: '我的材料', path: '/student/materials' }];
    case 'TEACHER':
      return [
        { key: 'teacher-patrol', label: '巡视记录', path: '/teacher/materials/new' },
        { key: 'teacher-audits', label: '材料审核', path: '/teacher/audits' },
      ];
    case 'COLLEGE_ADMIN':
      return [{ key: 'college-audits', label: '学院复核', path: '/college/audits' }];
    case 'SCHOOL_ADMIN':
      return [{ key: 'admin-overview', label: '系统管理', path: '/admin/overview' }];
    default:
      return [];
  }
});

const roleLabel = computed(() => auth.user?.primaryRole.replace('_', ' ') ?? '');

function logout() {
  auth.logout();
  clearTokens();
  router.push('/login');
}
</script>

<template>
  <a class="skip-link" href="#main-content">跳到主要内容</a>
  <a-config-provider :locale="zhCN">
    <a-layout class="app-shell">
      <a-layout-header v-if="!isLoginRoute" class="app-header">
        <div class="header-brand">
          <img class="school-logo" :src="schoolLogo" alt="潍坊理工学院校徽" />
          <div class="brand-copy">
            <strong>毕业生实习材料管理系统</strong>
            <span>WEIFANG · INTERNSHIP OPS</span>
          </div>
        </div>

        <div v-if="auth.user" class="role-chip">
          <span class="role-dot" aria-hidden="true"></span>
          {{ roleLabel }}
        </div>

        <a-menu
          :selected-keys="[activeKey]"
          mode="horizontal"
          theme="dark"
          class="header-menu"
        >
          <a-menu-item
            v-for="item in menuItems"
            :key="item.key"
            @click="router.push(item.path)"
          >
            {{ item.label }}
          </a-menu-item>
        </a-menu>

        <a-button
          v-if="auth.isAuthenticated"
          type="text"
          class="logout-button"
          @click="logout"
        >
          退出登录
        </a-button>
      </a-layout-header>

      <a-layout-content id="main-content" class="app-content" :class="{ 'login-content': isLoginRoute }">
        <router-view />
      </a-layout-content>
    </a-layout>
  </a-config-provider>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  background: transparent;
}

.app-header {
  position: sticky;
  top: 0;
  z-index: 20;
  display: flex;
  align-items: center;
  gap: 18px;
  min-height: 72px;
  height: auto;
  padding: 12px 28px;
  line-height: 1.2;
  border-bottom: 1px solid rgba(137, 213, 242, .16);
  background: rgba(4, 17, 30, .78);
  box-shadow: 0 18px 60px rgba(0, 0, 0, .18);
  backdrop-filter: blur(18px);
  -webkit-backdrop-filter: blur(18px);
}

.header-brand {
  display: flex;
  align-items: center;
  gap: 12px;
  min-width: 282px;
}

.school-logo {
  display: block;
  width: 176px;
  height: 48px;
  object-fit: contain;
  padding: 5px 9px;
  border: 1px solid rgba(255, 255, 255, .18);
  border-radius: 14px;
  background: rgba(255, 255, 255, .94);
  box-shadow: 0 12px 30px rgba(0, 0, 0, .2);
}

.brand-copy {
  display: flex;
  flex-direction: column;
  line-height: 1.25;
}

.brand-copy strong {
  color: #F4FAFF;
  font-size: 15px;
  font-weight: 850;
}

.brand-copy span {
  color: #7EA6C0;
  font-size: 10px;
  letter-spacing: .14em;
  text-transform: uppercase;
}

.role-chip {
  display: inline-flex;
  align-items: center;
  gap: 7px;
  padding: 7px 11px;
  line-height: 1.2;
  border: 1px solid rgba(83, 227, 255, .26);
  border-radius: 999px;
  color: #BDEFFF;
  background: rgba(83, 227, 255, .1);
  font-size: 10px;
  font-weight: 850;
  letter-spacing: .12em;
  white-space: nowrap;
}

.role-dot {
  width: 7px;
  height: 7px;
  border-radius: 50%;
  background: var(--u-mint);
  box-shadow: 0 0 14px rgba(101, 239, 182, .9);
}

.header-menu {
  flex: 1;
  min-width: 0;
  background: transparent;
  border-bottom: none !important;
}

.header-menu :deep(.ant-menu-item),
.header-menu :deep(.ant-menu-submenu-title) {
  height: 42px !important;
  line-height: 42px !important;
  margin: 0 3px !important;
  border-radius: 12px !important;
  color: #A9C2D6 !important;
  transition: color 160ms ease, background 160ms ease, transform 160ms ease;
}

.header-menu :deep(.ant-menu-item:hover) {
  color: #EAFBFF !important;
  background: rgba(83, 227, 255, .1) !important;
  transform: translateY(-1px);
}

.header-menu :deep(.ant-menu-item-selected) {
  color: #06111F !important;
  background: linear-gradient(135deg, #7BEAFF, #FFD98D) !important;
  box-shadow: 0 12px 28px rgba(83, 227, 255, .18);
}

.logout-button {
  color: #A9C2D6 !important;
  border: 1px solid rgba(154, 204, 230, .18) !important;
  border-radius: 999px !important;
  background: rgba(255, 255, 255, .05) !important;
}

.app-content {
  min-height: calc(100vh - 72px);
}

.login-content {
  min-height: 100vh;
}

@media (max-width: 900px) {
  .app-header {
    flex-wrap: wrap;
    padding: 10px 12px;
    gap: 8px;
  }

  .header-brand {
    min-width: 0;
    width: 100%;
    padding-right: 86px;
    gap: 8px;
  }

  .school-logo {
    width: 126px;
    height: 38px;
  }

  .brand-copy strong {
    font-size: 12px;
    white-space: nowrap;
  }

  .brand-copy span {
    display: none;
  }

  .role-chip {
    order: 3;
  }

  .header-menu {
    width: 100%;
    overflow-x: auto;
  }

  .logout-button {
    position: absolute;
    right: 12px;
    top: 13px;
  }
}
</style>