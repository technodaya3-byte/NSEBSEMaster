import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { ChevronLeft, ChevronRight, Search } from 'lucide-react';
import { api, type ApiEnvelope } from '@/lib/api';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';

interface ListingDto {
  exchangeCode: string;
  symbol: string;
  status: string;
}

interface InstrumentSummary {
  id: string;
  name: string;
  instrumentType: string;
  companyName: string;
  isin: string;
  sector: string | null;
  listings: ListingDto[];
}

interface PageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

const PAGE_SIZE = 20;

export function StocksPage() {
  const [search, setSearch] = useState('');
  const [query, setQuery] = useState('');
  const [exchange, setExchange] = useState('');
  const [type, setType] = useState('');
  const [page, setPage] = useState(0);

  useEffect(() => {
    const timer = setTimeout(() => {
      setQuery(search.trim());
      setPage(0);
    }, 350);
    return () => clearTimeout(timer);
  }, [search]);

  const { data, isLoading, isError } = useQuery({
    queryKey: ['instruments', query, exchange, type, page],
    queryFn: async () => {
      const params = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
      if (query) params.set('q', query);
      if (exchange) params.set('exchange', exchange);
      if (type) params.set('type', type);
      const { data } = await api.get<ApiEnvelope<PageResponse<InstrumentSummary>>>(
        `/instruments?${params.toString()}`,
      );
      return data.data;
    },
    placeholderData: keepPreviousData,
  });

  return (
    <div className="p-6">
      <header className="mb-6">
        <h1 className="text-2xl font-semibold">All Stocks</h1>
        <p className="text-sm text-muted-foreground">
          {data
            ? `${data.totalElements.toLocaleString('en-IN')} instruments across NSE and BSE`
            : 'Loading instrument master…'}
        </p>
      </header>

      <div className="mb-4 flex flex-wrap items-center gap-3">
        <div className="relative w-full max-w-sm">
          <Search className="absolute left-2.5 top-2.5 h-4 w-4 text-muted-foreground" />
          <Input
            className="pl-8"
            placeholder="Search by company, symbol or ISIN…"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
          />
        </div>
        <select
          className="h-9 rounded-md border border-border bg-card px-3 text-sm"
          value={exchange}
          onChange={(e) => {
            setExchange(e.target.value);
            setPage(0);
          }}
        >
          <option value="">All exchanges</option>
          <option value="NSE">NSE</option>
          <option value="BSE">BSE</option>
        </select>
        <select
          className="h-9 rounded-md border border-border bg-card px-3 text-sm"
          value={type}
          onChange={(e) => {
            setType(e.target.value);
            setPage(0);
          }}
        >
          <option value="">All types</option>
          <option value="EQUITY">Equity</option>
          <option value="ETF">ETF</option>
          <option value="INDEX">Index</option>
          <option value="OTHER">Other</option>
        </select>
      </div>

      <Card>
        <CardHeader className="pb-3">
          <CardTitle className="text-base">Instrument directory</CardTitle>
        </CardHeader>
        <CardContent>
          {isLoading ? (
            <div className="space-y-2">
              {Array.from({ length: 8 }).map((_, i) => (
                <div key={i} className="h-10 animate-pulse rounded-md bg-muted" />
              ))}
            </div>
          ) : isError ? (
            <p className="py-8 text-center text-sm text-danger">
              Failed to load instruments. Try again.
            </p>
          ) : !data || data.content.length === 0 ? (
            <div className="py-12 text-center">
              <p className="text-sm font-medium">No instruments found</p>
              <p className="text-xs text-muted-foreground">
                Adjust the search or filters. An admin can import the NSE/BSE master files under
                Admin → Import.
              </p>
            </div>
          ) : (
            <>
              <div className="overflow-x-auto">
                <table className="w-full text-sm">
                  <thead>
                    <tr className="border-b border-border text-left text-xs uppercase tracking-wide text-muted-foreground">
                      <th className="pb-2 pr-4 font-medium">Company</th>
                      <th className="pb-2 pr-4 font-medium">Type</th>
                      <th className="pb-2 pr-4 font-medium">Sector</th>
                      <th className="pb-2 pr-4 font-medium">ISIN</th>
                      <th className="pb-2 font-medium">Listings</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.content.map((instrument) => (
                      <tr
                        key={instrument.id}
                        className="border-b border-border/60 last:border-0 hover:bg-muted/50"
                      >
                        <td className="py-2.5 pr-4">
                          <div className="font-medium">
                            {instrument.listings.length > 0 ? (
                              <Link
                                className="hover:underline"
                                to={`/stocks/${instrument.listings[0].exchangeCode}/${instrument.listings[0].symbol}`}
                              >
                                {instrument.companyName}
                              </Link>
                            ) : (
                              instrument.companyName
                            )}
                          </div>
                          <div className="text-xs text-muted-foreground">
                            {instrument.listings
                              .map((listing) => `${listing.exchangeCode}: ${listing.symbol}`)
                              .join(' · ')}
                          </div>
                        </td>
                        <td className="py-2.5 pr-4">{instrument.instrumentType}</td>
                        <td className="py-2.5 pr-4 text-muted-foreground">
                          {instrument.sector ?? '—'}
                        </td>
                        <td className="py-2.5 pr-4 font-mono text-xs">{instrument.isin}</td>
                        <td className="py-2.5">
                          <div className="flex gap-1">
                            {instrument.listings.map((listing) => (
                              <span
                                key={`${listing.exchangeCode}-${listing.symbol}`}
                                className="rounded bg-muted px-1.5 py-0.5 text-xs text-muted-foreground"
                              >
                                {listing.exchangeCode}
                              </span>
                            ))}
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
              <div className="mt-4 flex items-center justify-between">
                <span className="text-xs text-muted-foreground">
                  Page {data.page + 1} of {Math.max(data.totalPages, 1)}
                </span>
                <div className="flex gap-2">
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={page === 0}
                    onClick={() => setPage((p) => p - 1)}
                  >
                    <ChevronLeft className="h-4 w-4" />
                    Prev
                  </Button>
                  <Button
                    variant="outline"
                    size="sm"
                    disabled={page + 1 >= data.totalPages}
                    onClick={() => setPage((p) => p + 1)}
                  >
                    Next
                    <ChevronRight className="h-4 w-4" />
                  </Button>
                </div>
              </div>
            </>
          )}
        </CardContent>
      </Card>
    </div>
  );
}
