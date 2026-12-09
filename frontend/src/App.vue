<script setup lang="ts">
import { computed, onMounted, watch } from 'vue';
import zhCN from 'ant-design-vue/es/locale/zh_CN';
import schoolLogo from './assets/wfit-logo.png';
import { useRoute, useRouter } from 'vue-router';
import { clearTokens } from './api/http';
import { useAuthStore } from './stores/auth';
import { useNoticeStore } from './stores/notice';

const route = useRoute();
const router = useRouter();
const auth = useAuthStore();
const noticeStore = useNoticeStore();

watch(() => auth.isAuthenticated, authenticated => {
  if (authenticated && import.meta.env.MODE !== 'test') {
    noticeStore.fetch();
  }
}, { immediate: true });

onMounted(() => {
  if (auth.isAuthenticated && import.meta.env.MODE !== 'test') {
    noticeStore.fetch();
  }
});

const isLoginRoute = computed(() => route.path === '/login');

const activeKey = computed(() => {
  if (route.path.startsWith('/student/internship')) return 'student-internship';
  if (route.path.startsWith('/student/materials')) return 'student-materials';
  if (route.path.startsWith('/teacher/materials')) return 'teacher-patrol';
  if (route.path.startsWith('/teacher/audits')) return 'teacher-audits';
  if (route.path.startsWith('/college/audits')) return 'college-audits';
  if (route.path.startsWith('/paper-checks')) return 'paper-checks';
  if (route.path.startsWith('/dispersed')) return 'dispersed';
  if (route.path.startsWith('/notices')) return 'notices';
  if (route.path.startsWith('/scores')) return 'scores';
  if (route.path.startsWith('/awards')) return 'awards';
  if (route.path.startsWith('/reports')) return 'reports';
  if (route.path.startsWith('/admin/')) return 'admin-overview';
  return '';
});

const noticeMenuItems = [
  { key: 'notices', label: '消息', path: '/notices' },
];

const menuItems = computed(() => {
  switch (auth.user?.primaryRole) {
    case 'STUDENT':
      return [
        ...noticeMenuItems,
        { key: 'student-materials', label: '我的材料', path: '/student/materials' },
        { key: 'student-internship', label: '实习信息', path: '/student/internship' },
        { key: 'dispersed', label: '分散实习', path: '/dispersed' },
        { key: 'scores', label: '成绩查询', path: '/scores' },
        { key: 'awards', label: '评优申报', path: '/awards' },
      ];
    case 'TEACHER':
      return [
        ...noticeMenuItems,
        { key: 'teacher-patrol', label: '巡视记录', path: '/teacher/materials/new' },
        { key: 'dispersed', label: '分散实习审核', path: '/dispersed' },
        { key: 'teacher-audits', label: '材料审核', path: '/teacher/audits' },
        { key: 'scores', label: '成绩录入', path: '/scores' },
        { key: 'awards', label: '评优推荐', path: '/awards' },
      ];
    case 'COLLEGE_ADMIN':
      return [
        ...noticeMenuItems,
        { key: 'college-audits', label: '学院复核', path: '/college/audits' },
        { key: 'dispersed', label: '分散实习审核', path: '/dispersed' },
        { key: 'paper-checks', label: '纸质核对', path: '/paper-checks' },
        { key: 'scores', label: '成绩复核', path: '/scores' },
        { key: 'awards', label: '评优复核', path: '/awards' },
        { key: 'reports', label: '报表中心', path: '/reports' },
      ];
    case 'SCHOOL_ADMIN':
      return [
        ...noticeMenuItems,
        { key: 'admin-overview', label: '系统管理', path: '/admin/overview' },
        { key: 'dispersed', label: '分散实习管理', path: '/dispersed' },
        { key: 'paper-checks', label: '纸质归档', path: '/paper-checks' },
        { key: 'scores', label: '成绩发布', path: '/scores' },
        { key: 'awards', label: '评优管理', path: '/awards' },
        { key: 'reports', label: '报表中心', path: '/reports' },
      ];
    default:
      return [];
  }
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
      <a-layout-header v-if="!isLoginRoute" class="app-header">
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
          <a-menu-item
            v-for="item in menuItems"
            :key="item.key"
            @click="router.push(item.path)"
          >
            {{ item.label }}
          </a-menu-item>
        </a-menu>

        <div v-if="auth.isAuthenticated" class="header-actions">
          <a-badge :count="noticeStore.unreadCount" :offset="[-4, 4]">
            <a-button type="text" class="notice-button" @click="router.push('/notices')">
              消息
            </a-button>
          </a-badge>
          <a-button type="text" class="logout-button" @click="logout">
            退出登录
          </a-button>
        </div>
      </a-layout-header>

      <a-layout-content class="app-content" :class="{ 'login-content': isLoginRoute }">
        <router-view />
      </a-layout-content>
    </a-layout>
  </a-config-provider>
</template>

<style scoped>
.app-shell {
  min-height: 100vh;
  background: #F8F6F0;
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
  background: #172F4F;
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
  color: #AFC0D4;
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

.header-actions {
  display: flex;
  align-items: center;
  gap: 6px;
}

.notice-button,
.logout-button {
  color: #D7E0EA !important;
}

.app-content {
  min-height: calc(100vh - 56px);
}

.login-content {
  min-height: 100vh;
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
    padding-right: 76px;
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