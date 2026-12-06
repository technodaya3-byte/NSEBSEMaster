import { useEffect } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link } from 'react-router-dom';
import { api, type ApiEnvelope } from '@/lib/api';
import { useAuthStore, type AuthUser } from '@/stores/auth';
import {
  fetchMarketOverview,
  formatPrice,
  formatVolume,
  changeColor,
  type Quote,
} from '@/lib/marketApi';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';

function QuoteTable({ title, quotes }: { title: string; quotes: Quote[] }) {
  return (
    <Card>
      <CardHeader className="pb-3">
        <CardTitle className="text-sm">{title}</CardTitle>
      </CardHeader>
      <CardContent>
        {quotes.length === 0 ? (
          <p className="py-6 text-center text-xs text-muted-foreground">
            No quote data yet. Quotes appear as stocks are tracked.
          </p>
        ) : (
          <table className="w-full text-sm">
            <tbody>
              {quotes.map((quote) => (
                <tr key={`${quote.exchange}-${quote.symbol}`} className="border-b border-border/50 last:border-0">
                  <td className="py-2">
                    <Link
                      to={`/stocks/${quote.exchange}/${quote.symbol}`}
                      className="font-medium hover:underline"
                    >
                      {quote.symbol}
                    </Link>
                    <div className="text-xs text-muted-foreground">{quote.exchange}</div>
                  </td>
                  <td className="py-2 text-right font-medium">{formatPrice(quote.ltp)}</td>
                  <td className={`py-2 pl-3 text-right text-xs font-medium ${changeColor(quote.changePercent)}`}>
                    {quote.changePercent !== null && quote.changePercent >= 0 ? '+' : ''}
                    {quote.changePercent !== null ? quote.changePercent.toFixed(2) : '—'}%
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </CardContent>
    </Card>
  );
}

export function DashboardPage() {
  const setUser = useAuthStore((s) => s.setUser);
  const user = useAuthStore((s) => s.user);

  const { data: me } = useQuery({
    queryKey: ['me'],
    queryFn: async () => {
      const { data } = await api.get<ApiEnvelope<AuthUser>>('/users/me');
      return data.data;
    },
  });

  const { data: overview, isLoading, isError } = useQuery({
    queryKey: ['market-overview'],
    queryFn: fetchMarketOverview,
    refetchInterval: 30_000,
  });

  useEffect(() => {
    if (me) {
      setUser(me);
    }
  }, [me, setUser]);

  const nifty = overview?.indices.find((index) => index.code === 'NIFTY50');
  const sensex = overview?.indices.find((index) => index.code === 'SENSEX');
  const statusLabel =
    overview?.marketStatus === 'OPEN'
      ? 'Market open'
      : overview?.marketStatus === 'PRE_OPEN'
        ? 'Pre-open'
        : 'Market closed';

  return (
    <div className="space-y-6 p-6">
      <header className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 className="text-2xl font-semibold">Dashboard</h1>
          <p className="text-sm text-muted-foreground">
            Welcome{user ? `, ${user.fullName}` : ''}.
          </p>
        </div>
        {overview && (
          <span
            className={`rounded px-2 py-1 text-xs font-medium ${
              overview.marketStatus === 'OPEN'
                ? 'bg-emerald-500/15 text-emerald-500'
                : 'bg-muted text-muted-foreground'
            }`}
          >
            {statusLabel} · IST
          </span>
        )}
      </header>

      {isError && (
        <p className="text-sm text-red-500">
          Failed to load market overview. The market data provider may be unavailable.
        </p>
      )}

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <Card>
          <CardHeader>
            <CardTitle className="text-sm text-muted-foreground">NIFTY 50</CardTitle>
          </CardHeader>
          <CardContent>
            <p className="text-lg font-medium">{nifty ? formatPrice(nifty.value) : '—'}</p>
            <p className={`text-xs font-medium ${changeColor(nifty?.changePercent)}`}>
              {nifty
                ? `${nifty.change >= 0 ? '+' : ''}${formatPrice(nifty.change)} (${nifty.changePercent.toFixed(2)}%)`
                : '—'}
            </p>
          </CardContent>
        </Card>
        <Card>
          <CardHeader>
            <CardTitle className="text-sm text-muted-foreground">SENSEX</CardTitle>
          </CardHeader>
          <CardContent>
            <p className="text-lg font-medium">{sensex ? formatPrice(sensex.value) : '—'}</p>
            <p className={`text-xs font-medium ${changeColor(sensex?.changePercent)}`}>
              {sensex
                ? `${sensex.change >= 0 ? '+' : ''}${formatPrice(sensex.change)} (${sensex.changePercent.toFixed(2)}%)`
                : '—'}
            </p>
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
            <CardTitle className="text-sm text-muted-foreground">Market breadth</CardTitle>
          </CardHeader>
          <CardContent>
            {overview ? (
              <>
                <p className="text-lg font-medium">
                  <span className="text-emerald-500">{overview.breadth.advances}</span>
                  {' / '}
                  <span className="text-red-500">{overview.breadth.declines}</span>
                  {' / '}
                  <span className="text-muted-foreground">{overview.breadth.unchanged}</span>
                </p>
                <p className="text-xs text-muted-foreground">Advances / declines / unchanged</p>
              </>
            ) : (
              <p className="text-lg font-medium">—</p>
            )}
          </CardContent>
        </Card>
      </div>

      <div className="grid gap-4 lg:grid-cols-2">
        {isLoading ? (
          Array.from({ length: 2 }).map((_, i) => (
            <Card key={i}>
              <CardContent className="space-y-2 py-6">
                {Array.from({ length: 5 }).map((_, j) => (
                  <div key={j} className="h-8 animate-pulse rounded-md bg-muted" />
                ))}
              </CardContent>
            </Card>
          ))
        ) : (
          <>
            <QuoteTable title="Top gainers" quotes={overview?.topGainers ?? []} />
            <QuoteTable title="Top losers" quotes={overview?.topLosers ?? []} />
            <QuoteTable title="Most active by volume" quotes={overview?.mostActive ?? []} />
            <Card>
              <CardHeader className="pb-3">
                <CardTitle className="text-sm">All indices</CardTitle>
              </CardHeader>
              <CardContent>
                <table className="w-full text-sm">
                  <tbody>
                    {(overview?.indices ?? []).map((index) => (
                      <tr key={index.code} className="border-b border-border/50 last:border-0">
                        <td className="py-2 font-medium">{index.name}</td>
                        <td className="py-2 text-right font-medium">{formatPrice(index.value)}</td>
                        <td className={`py-2 pl-3 text-right text-xs font-medium ${changeColor(index.changePercent)}`}>
                          {index.change >= 0 ? '+' : ''}
                          {index.changePercent.toFixed(2)}%
                        </td>
                        <td className="py-2 pl-3 text-right text-[10px] uppercase text-muted-foreground">
                          {index.freshness}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
                {overview && (
                  <p className="mt-3 text-[10px] text-muted-foreground">
                    Source: {overview.indices[0]?.provider ?? '—'} · as of{' '}
                    {new Date(overview.asOf).toLocaleTimeString('en-IN')} · volume leaders
                    tracked via {formatVolume(overview.mostActive[0]?.volume ?? 0)} top volume
                  </p>
                )}
              </CardContent>
            </Card>
          </>
        )}
      </div>
    </div>
  );
}
