import { createRouter, createWebHistory, RouteRecordRaw } from 'vue-router';
import { useAuthStore } from '../stores/auth';

const routes: RouteRecordRaw[] = [
  {
    path: '/login',
    name: 'login',
    component: () => import('../views/auth/LoginView.vue'),
    meta: { public: true },
  },
  {
    path: '/403',
    name: 'forbidden',
    component: () => import('../views/ForbiddenView.vue'),
    meta: { public: true },
  },
  {
    path: '/student/materials',
    name: 'student-materials',
    component: () => import('../views/student/MyMaterialsView.vue'),
    meta: { roles: ['STUDENT'] },
  },
  {
    path: '/student/internship',
    name: 'student-internship',
    component: () => import('../views/student/InternshipProfileView.vue'),
    meta: { roles: ['STUDENT'] },
  },
  {
    path: '/student/materials/new',
    name: 'student-material-new',
    component: () => import('../views/student/MaterialEditorView.vue'),
    meta: { roles: ['STUDENT'] },
  },
  {
    path: '/student/materials/:id/edit',
    name: 'student-material-edit',
    component: () => import('../views/student/MaterialEditorView.vue'),
    meta: { roles: ['STUDENT'] },
  },
  {
    path: '/teacher/materials/new',
    name: 'teacher-material-new',
    component: () => import('../views/teacher/TeacherPatrolView.vue'),
    meta: { roles: ['TEACHER'] },
  },
  {
    path: '/teacher/audits',
    name: 'teacher-audits',
    component: () => import('../views/teacher/AuditQueueView.vue'),
    meta: { roles: ['TEACHER'] },
  },
  {
    path: '/college/audits',
    name: 'college-audits',
    component: () => import('../views/college/CollegeAuditView.vue'),
    meta: { roles: ['COLLEGE_ADMIN'] },
  },
  {
    path: '/admin/overview',
    name: 'admin-overview',
    component: () => import('../views/admin/AdminOverviewView.vue'),
    meta: { roles: ['SCHOOL_ADMIN'] },
  },
  {
    path: '/admin/modules/:module',
    name: 'admin-module',
    component: () => import('../views/admin/AdminModuleView.vue'),
    meta: { roles: ['SCHOOL_ADMIN'] },
  },
  {
    path: '/dispersed',
    name: 'dispersed',
    component: () => import('../views/student/DispersedInternshipView.vue'),
    meta: { roles: ['STUDENT', 'TEACHER', 'COLLEGE_ADMIN', 'SCHOOL_ADMIN'] },
  },
  {
    path: '/notices',
    name: 'notices',
    component: () => import('../views/NoticeCenterView.vue'),
  },
  {
    path: '/scores',
    name: 'scores',
    component: () => import('../views/ScoreManagementView.vue'),
  },
  {
    path: '/awards',
    name: 'awards',
    component: () => import('../views/AwardManagementView.vue'),
  },
  {
    path: '/paper-checks',
    name: 'paper-checks',
    component: () => import('../views/PaperArchiveView.vue'),
    meta: { roles: ['COLLEGE_ADMIN', 'SCHOOL_ADMIN'] },
  },
  {
    path: '/reports',
    name: 'reports',
    component: () => import('../views/ReportsArchiveView.vue'),
    meta: { roles: ['COLLEGE_ADMIN', 'SCHOOL_ADMIN'] },
  },
  {
    path: '/',
    redirect: () => {
      const auth = useAuthStore();
      return auth.homePath();
    },
  },
  {
    path: '/:pathMatch(.*)*',
    redirect: '/403',
  },
];

export const router = createRouter({
  history: createWebHistory(),
  routes,
});

router.beforeEach(async to => {
  const auth = useAuthStore();

  if (to.meta.public) {
    return true;
  }

  if (!auth.accessToken) {
    return { path: '/login', query: { redirect: to.fullPath } };
  }

  if (!auth.user) {
    await auth.profile();
  }

  if (!auth.user) {
    return { path: '/login', query: { redirect: to.fullPath } };
  }

  const roles = to.meta.roles as string[] | undefined;
  if (roles && !roles.includes(auth.user.primaryRole)) {
    return '/403';
  }

  return true;
});
