import { mount } from '@vue/test-utils';
import { describe, expect, it } from 'vitest';
import UGlassCard from '../../src/components/uiverse/UGlassCard.vue';
import UGradientButton from '../../src/components/uiverse/UGradientButton.vue';
import UFloatingInput from '../../src/components/uiverse/UFloatingInput.vue';
import USwitch from '../../src/components/uiverse/USwitch.vue';
import UOrbitLoader from '../../src/components/uiverse/UOrbitLoader.vue';

describe('uiverse impact components', () => {
  it('glassCardRendersSlot', () => {
    const wrapper = mount(UGlassCard, { slots: { default: '材料工作台' } });
    expect(wrapper.text()).toContain('材料工作台');
  });

  it('gradientButtonEmitsClick', async () => {
    const wrapper = mount(UGradientButton, { slots: { default: '提交审核' } });
    await wrapper.trigger('click');
    expect(wrapper.emitted('click')).toHaveLength(1);
    expect(wrapper.text()).toContain('提交审核');
  });

  it('gradientButtonDisablesWhileLoading', () => {
    const wrapper = mount(UGradientButton, { props: { loading: true }, slots: { default: '提交中' } });
    expect(wrapper.find('button').attributes('disabled')).toBeDefined();
    expect(wrapper.find('button').attributes('aria-busy')).toBe('true');
  });

  it('floatingInputUpdatesModelValue', async () => {
    const wrapper = mount(UFloatingInput, {
      props: { label: '账号', modelValue: '' },
    });
    await wrapper.find('input').setValue('student01');
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual(['student01']);
  });

  it('switchTogglesModelValue', async () => {
    const wrapper = mount(USwitch, { props: { modelValue: false, label: '实时刷新' } });
    await wrapper.find('button').trigger('click');
    expect(wrapper.emitted('update:modelValue')?.[0]).toEqual([true]);
  });

  it('orbitLoaderExposesAccessibleStatus', () => {
    const wrapper = mount(UOrbitLoader, { props: { label: '加载中' } });
    expect(wrapper.attributes('role')).toBe('status');
    expect(wrapper.text()).toContain('加载中');
  });
});