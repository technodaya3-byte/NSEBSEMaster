import { useEffect } from 'react';
import { useQuery } from '@tanstack/react-query';
import { api, type ApiEnvelope } from '@/lib/api';
import { useAuthStore, type AuthUser } from '@/stores/auth';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';

export function DashboardPage() {
  const setUser = useAuthStore((s) => s.setUser);
  const user = useAuthStore((s) => s.user);

  const { data, isError } = useQuery({
    queryKey: ['me'],
    queryFn: async () => {
      const { data } = await api.get<ApiEnvelope<AuthUser>>('/users/me');
      return data.data;
    },
  });

  useEffect(() => {
    if (data) {
      setUser(data);
    }
  }, [data, setUser]);

  return (
    <div className="p-6">
      <header className="mb-6">
        <h1 className="text-2xl font-semibold">Dashboard</h1>
        <p className="text-sm text-muted-foreground">
          Welcome{user ? `, ${user.fullName}` : ''}. Market data modules arrive in Phase 2–3.
        </p>
      </header>
      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card>
          <CardHeader>
            <CardTitle className="text-sm text-muted-foreground">NIFTY 50</CardTitle>
          </CardHeader>
          <CardContent>
            <p className="text-lg font-medium">—</p>
            <p className="text-xs text-muted-foreground">Phase 3: live quotes</p>
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <CardTitle className="text-sm text-muted-foreground">SENSEX</CardTitle>
          </CardHeader>
          <CardContent>
            <p className="text-lg font-medium">—</p>
            <p className="text-xs text-muted-foreground">Phase 3: live quotes</p>
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <CardTitle className="text-sm text-muted-foreground">Portfolio value</CardTitle>
          </CardHeader>
          <CardContent>
            <p className="text-lg font-medium">—</p>
            <p className="text-xs text-muted-foreground">Phase 7: portfolios</p>
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <CardTitle className="text-sm text-muted-foreground">Account</CardTitle>
          </CardHeader>
          <CardContent>
            <p className="truncate text-lg font-medium">{isError ? '—' : (data?.email ?? '…')}</p>
            <p className="text-xs text-muted-foreground">
              {data?.emailVerified ? 'Email verified' : 'Email not verified'}
            </p>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
