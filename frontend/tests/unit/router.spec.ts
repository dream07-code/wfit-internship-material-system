import { describe, expect, it } from 'vitest';
import { scrollBehavior } from '../../src/router/scrollBehavior';

describe('router scroll behavior', () => {
  it('restoresSavedPosition', () => {
    const saved = { left: 12, top: 48, behavior: 'auto' as ScrollBehavior };
    expect(scrollBehavior({} as never, {} as never, saved)).toEqual(saved);
  });

  it('returnsToTopOnNewRoute', () => {
    expect(scrollBehavior({} as never, {} as never, undefined)).toEqual({ left: 0, top: 0 });
  });
});