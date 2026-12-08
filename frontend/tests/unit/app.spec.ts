import { mount } from '@vue/test-utils';
import { describe, expect, it } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';
import { createMemoryHistory, createRouter } from 'vue-router';
import Antd from 'ant-design-vue';
import App from '../../src/App.vue';

describe('App', () => {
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
