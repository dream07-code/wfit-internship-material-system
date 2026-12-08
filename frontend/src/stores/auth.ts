import { defineStore } from 'pinia';
import { authApi, UserProfile } from '../api/auth';
import { clearTokens, extractErrorMessage, getAccessToken, getRefreshToken, setTokens } from '../api/http';

interface AuthState {
  accessToken: string | null;
  refreshToken: string | null;
  user: UserProfile | null;
  error: string;
  loading: boolean;
}

export const useAuthStore = defineStore('auth', {
  state: (): AuthState => ({
    accessToken: getAccessToken(),
    refreshToken: getRefreshToken(),
    user: null,
    error: '',
    loading: false,
  }),
  getters: {
    isAuthenticated: state => Boolean(state.accessToken),
  },
  actions: {
    async login(username: string, password: string): Promise<boolean> {
      this.loading = true;
      this.error = '';
      try {
        const result = await authApi.login(username, password);
        setTokens(result.accessToken, result.refreshToken);
        this.accessToken = result.accessToken;
        this.refreshToken = result.refreshToken;
        this.user = result.user;
        return true;
      } catch (error) {
        clearTokens();
        this.accessToken = null;
        this.refreshToken = null;
        this.user = null;
        this.error = extractErrorMessage(error, '登录失败');
        return false;
      } finally {
        this.loading = false;
      }
    },

    async profile(): Promise<void> {
      if (!this.accessToken) {
        return;
      }
      try {
        this.user = await authApi.me();
      } catch {
        clearTokens();
        this.accessToken = null;
        this.refreshToken = null;
        this.user = null;
      }
    },

    logout(): void {
      clearTokens();
      this.accessToken = null;
      this.refreshToken = null;
      this.user = null;
      this.error = '';
    },

    hasPermission(permission: string): boolean {
      return Boolean(this.user?.permissions?.includes(permission));
    },

    homePath(): string {
      switch (this.user?.primaryRole) {
        case 'STUDENT':
          return '/student/materials';
        case 'TEACHER':
          return '/teacher/audits';
        case 'COLLEGE_ADMIN':
          return '/college/audits';
        case 'SCHOOL_ADMIN':
          return '/admin/overview';
        default:
          return '/login';
      }
    },
  },
});
