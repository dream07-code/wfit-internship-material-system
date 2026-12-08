import { http } from './http';

export interface UserProfile {
  id: number;
  username: string;
  realName: string;
  primaryRole: string;
  deptId: number | null;
  managedDeptId: number | null;
  permissions: string[];
}

export interface LoginResult {
  accessToken: string;
  refreshToken: string;
  expiresIn: number;
  user: UserProfile;
}

export const authApi = {
  async login(username: string, password: string): Promise<LoginResult> {
    const response = await http.post('/auth/login', { username, password });
    return response.data.data;
  },

  async me(): Promise<UserProfile> {
    const response = await http.get('/auth/me');
    return response.data.data;
  },

  async refresh(refreshToken: string): Promise<LoginResult> {
    const response = await http.post('/auth/refresh', { refreshToken });
    return response.data.data;
  },
};
