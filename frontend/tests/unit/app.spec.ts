import { mount } from '@vue/test-utils';
import { describe, expect, it } from 'vitest';
import App from '../../src/App.vue';

describe('App', () => {
  it('appShowsSystemName', () => {
    const wrapper = mount(App);
    expect(wrapper.text()).toContain('毕业生实习材料管理系统');
  });
});
