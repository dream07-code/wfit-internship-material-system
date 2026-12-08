import { beforeEach, describe, expect, it, vi } from 'vitest';
import { createPinia, setActivePinia } from 'pinia';

vi.mock('../../src/api/auth', () => ({
  authApi: {
    login: vi.fn(),
    me: vi.fn(),
    refresh: vi.fn(),
  },
}));

import { authApi } from '../../src/api/auth';
import { useAuthStore } from '../../src/stores/auth';

describe('auth store', () => {
  beforeEach(() => {
    setActivePinia(createPinia());
    localStorage.clear();
    vi.clearAllMocks();
  });

  it('authStoreHandlesInvalidLogin', async () => {
    vi.mocked(authApi.login).mockRejectedValue({
      response: {
        data: {
          code: 40100,
          message: 'invalid username or password',
        },
      },
    });

    const store = useAuthStore();
    const result = await store.login('student', 'wrong-password');

    expect(result).toBe(false);
    expect(store.error).toBe('invalid username or password');
    expect(store.user).toBeNull();
    expect(localStorage.getItem('access_token')).toBeNull();
    expect(localStorage.getItem('refresh_token')).toBeNull();
  });
});
