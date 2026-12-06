import { api, type ApiEnvelope } from '@/lib/api';

export type Freshness = 'LIVE' | 'DELAYED' | 'EOD';

export interface Quote {
  exchange: string;
  symbol: string;
  companyName: string;
  isin: string | null;
  ltp: number;
  previousClose: number | null;
  change: number | null;
  changePercent: number | null;
  open: number | null;
  high: number | null;
  low: number | null;
  volume: number;
  turnover: number | null;
  vwap: number | null;
  bid: number | null;
  ask: number | null;
  tradingStatus: string | null;
  freshness: Freshness;
  provider: string;
  sourceTimestamp: string | null;
  retrievedAt: string;
  stale: boolean;
}

export interface PriceBar {
  date: string;
  open: number;
  high: number;
  low: number;
  close: number;
  volume: number;
  vwap: number | null;
  provider: string;
}

export interface IndexQuote {
  code: string;
  name: string;
  value: number;
  change: number;
  changePercent: number;
  provider: string;
  freshness: Freshness;
}

export interface Breadth {
  advances: number;
  declines: number;
  unchanged: number;
}

export interface MarketOverview {
  marketStatus: 'PRE_OPEN' | 'OPEN' | 'CLOSED';
  indices: IndexQuote[];
  topGainers: Quote[];
  topLosers: Quote[];
  mostActive: Quote[];
  breadth: Breadth;
  asOf: string;
}

export async function fetchQuote(exchange: string, symbol: string, forceRefresh = false) {
  const { data } = await api.get<ApiEnvelope<Quote>>(
    `/quotes/${exchange}/${symbol}?forceRefresh=${forceRefresh}`,
  );
  return data.data;
}

export async function fetchHistory(exchange: string, symbol: string, range: string) {
  const { data } = await api.get<ApiEnvelope<PriceBar[]>>(
    `/historical-prices?exchange=${exchange}&symbol=${symbol}&range=${range}`,
  );
  return data.data;
}

export async function fetchMarketOverview() {
  const { data } = await api.get<ApiEnvelope<MarketOverview>>('/markets/overview');
  return data.data;
}

export function formatPrice(value: number | null | undefined): string {
  if (value === null || value === undefined) return '—';
  return value.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 });
}

export function formatVolume(value: number | null | undefined): string {
  if (value === null || value === undefined) return '—';
  if (value >= 10_000_000) return `${(value / 10_000_000).toFixed(2)} Cr`;
  if (value >= 100_000) return `${(value / 100_000).toFixed(2)} L`;
  if (value >= 1_000) return `${(value / 1_000).toFixed(1)} K`;
  return String(value);
}

export function changeColor(changePercent: number | null | undefined): string {
  if (changePercent === null || changePercent === undefined) return 'text-muted-foreground';
  if (changePercent > 0) return 'text-emerald-500';
  if (changePercent < 0) return 'text-red-500';
  return 'text-muted-foreground';
}
