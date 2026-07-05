import { useMutation, useQueryClient } from '@tanstack/react-query';
import { useNavigate } from 'react-router-dom';
import { apiClient, tokenStorage } from '@/api/client';
import type { UserSummary } from '@/types';

interface AuthResponse {
  accessToken: string;
  refreshToken: string;
  user: UserSummary;
}

export function useLogin() {
  const navigate = useNavigate();
  return useMutation({
    mutationFn: async (creds: { email: string; password: string }) => {
      const { data } = await apiClient.post<AuthResponse>('/auth/login', creds);
      return data;
    },
    onSuccess: (data) => {
      tokenStorage.set(data.accessToken, data.refreshToken);
      localStorage.setItem('user', JSON.stringify(data.user));
      navigate('/');
    },
  });
}

export function useLogout() {
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: async () => {
      const refreshToken = tokenStorage.getRefresh();
      if (refreshToken) await apiClient.post('/auth/logout', { refreshToken });
    },
    onSettled: () => {
      tokenStorage.clear();
      localStorage.removeItem('user');
      queryClient.clear();
      navigate('/login');
    },
  });
}

export function getCurrentUser(): UserSummary | null {
  const raw = localStorage.getItem('user');
  return raw ? JSON.parse(raw) : null;
}
