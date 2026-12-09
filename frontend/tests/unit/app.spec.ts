import { mount } from '@vue/test-utils';
import { describe, expect, it } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';
import { createMemoryHistory, createRouter } from 'vue-router';
import Antd from 'ant-design-vue';
import App from '../../src/App.vue';
import { useAuthStore } from '../../src/stores/auth';

describe('App', () => {
  it('appHidesGlobalChromeOnLogin', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/login', component: { template: '<div />' } },
        { path: '/', component: { template: '<div />' } },
      ],
    });

    await router.push('/login');
    await router.isReady();

    const wrapper = mount(App, {
      global: {
        plugins: [pinia, router, Antd],
      },
    });

    expect(wrapper.find('header').exists()).toBe(false);
    expect(wrapper.text()).not.toContain('退出登录');
  });

  it('appShowsOnlyRoleMenu', async () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const auth = useAuthStore(pinia);
    auth.accessToken = 'token';
    auth.user = {
      id: 1,
      username: 'student01',
      realName: '演示学生',
      primaryRole: 'STUDENT',
      deptId: 1,
      managedDeptId: null,
      permissions: [],
    };
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/login', component: { template: '<div />' } },
        { path: '/student/materials', component: { template: '<div />' } },
        { path: '/admin/overview', component: { template: '<div />' } },
      ],
    });

    await router.push('/student/materials');
    await router.isReady();

    const wrapper = mount(App, {
      global: {
        plugins: [pinia, router, Antd],
      },
    });

    expect(wrapper.text()).toContain('我的材料');
    expect(wrapper.text()).not.toContain('系统管理');
    expect(wrapper.text()).toContain('退出登录');
  });
  it('appProvidesSkipLink', () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: { template: '<div />' } }],
    });

    const wrapper = mount(App, {
      global: {
        plugins: [pinia, router, Antd],
      },
    });

    expect(wrapper.find('a.skip-link').attributes('href')).toBe('#main-content');
  });

  it('appShowsSystemName', () => {
    const pinia = createPinia();
    setActivePinia(pinia);
    const router = createRouter({
      history: createMemoryHistory(),
      routes: [{ path: '/', component: { template: '<div />' } }],
    });

    const wrapper = mount(App, {
      global: {
        plugins: [pinia, router, Antd],
      },
    });

    expect(wrapper.text()).toContain('毕业生实习材料管理系统');
  });
});
