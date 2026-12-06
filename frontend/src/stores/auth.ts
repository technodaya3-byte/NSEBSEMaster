import { create } from 'zustand';
import { api, tokenStorage, type ApiEnvelope } from '@/lib/api';

export interface AuthUser {
  id: string;
  email: string;
  fullName: string;
  emailVerified: boolean;
  roles: string[];
}

interface AuthState {
  user: AuthUser | null;
  isAuthenticated: boolean;
  setUser: (user: AuthUser | null) => void;
  login: (email: string, password: string) => Promise<AuthUser>;
  register: (email: string, password: string, fullName: string) => Promise<void>;
  logout: () => Promise<void>;
}

interface AuthResponsePayload {
  tokens: { accessToken: string; refreshToken: string };
  user: AuthUser;
}

export const useAuthStore = create<AuthState>((set) => ({
  user: null,
  isAuthenticated: Boolean(tokenStorage.getAccess()),

  setUser: (user) => set({ user, isAuthenticated: user !== null }),

  login: async (email, password) => {
    const { data } = await api.post<ApiEnvelope<AuthResponsePayload>>('/auth/login', {
      email,
      password,
    });
    tokenStorage.setTokens(data.data.tokens.accessToken, data.data.tokens.refreshToken);
    set({ user: data.data.user, isAuthenticated: true });
    return data.data.user;
  },

  register: async (email, password, fullName) => {
    await api.post<ApiEnvelope<void>>('/auth/register', { email, password, fullName });
  },

  logout: async () => {
    const refresh = tokenStorage.getRefresh();
    try {
      if (refresh) {
        await api.post('/auth/logout', { refreshToken: refresh });
      }
    } finally {
      tokenStorage.clear();
      set({ user: null, isAuthenticated: false });
    }
  },
}));
