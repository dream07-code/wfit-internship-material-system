import { flushPromises, mount } from '@vue/test-utils';
import { describe, expect, it, vi } from 'vitest';
import { createMemoryHistory, createRouter } from 'vue-router';
import Antd from 'ant-design-vue';
import AdminOverviewView from '../../src/views/admin/AdminOverviewView.vue';

describe('AdminOverviewView', () => {
  it('opensModuleFromEntryButton', async () => {
    window.matchMedia = vi.fn().mockImplementation((query: string) => ({
      matches: false,
      media: query,
      onchange: null,
      addListener: vi.fn(),
      removeListener: vi.fn(),
      addEventListener: vi.fn(),
      removeEventListener: vi.fn(),
      dispatchEvent: vi.fn(),
    }));

    const router = createRouter({
      history: createMemoryHistory(),
      routes: [
        { path: '/admin/overview', component: AdminOverviewView },
        { path: '/admin/modules/:module', component: { template: '<div />' } },
      ],
    });
    await router.push('/admin/overview');
    await router.isReady();

    const wrapper = mount(AdminOverviewView, {
      global: {
        plugins: [router, Antd],
      },
    });

    const entryButton = wrapper.findAll('button').find(button => button.text().includes('进入模块'));
    expect(entryButton).toBeDefined();
    await entryButton!.trigger('click');
    await flushPromises();
    await router.isReady();

    expect(router.currentRoute.value.path).toBe('/admin/modules/organization');
  });
});