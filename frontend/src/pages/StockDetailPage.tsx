import { useEffect, useRef, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import {
  createChart,
  CandlestickSeries,
  HistogramSeries,
  type IChartApi,
  type ISeriesApi,
  type UTCTimestamp,
} from 'lightweight-charts';
import { useParams, Link } from 'react-router-dom';
import { ArrowLeft } from 'lucide-react';
import {
  fetchHistory,
  fetchQuote,
  formatPrice,
  formatVolume,
  changeColor,
  type PriceBar,
  type Quote,
} from '@/lib/marketApi';
import { useLiveQuote } from '@/hooks/useLiveQuote';
import { Card, CardContent, CardHeader, CardTitle } from '@/components/ui/card';
import { Button } from '@/components/ui/button';

const RANGES = ['1D', '1W', '1M', '3M', '6M', '1Y', '3Y', '5Y'] as const;

function FreshnessBadge({ quote }: { quote: Quote }) {
  const styles: Record<string, string> = {
    LIVE: 'bg-emerald-500/15 text-emerald-500',
    DELAYED: 'bg-amber-500/15 text-amber-500',
    EOD: 'bg-slate-500/15 text-slate-400',
  };
  return (
    <span className={`rounded px-1.5 py-0.5 text-[10px] font-semibold tracking-wide ${styles[quote.freshness]}`}>
      {quote.freshness}
    </span>
  );
}

function toTime(date: string): UTCTimestamp {
  return Math.floor(new Date(`${date}T00:00:00Z`).getTime() / 1000) as UTCTimestamp;
}

export function StockDetailPage() {
  const { exchange = '', symbol = '' } = useParams();
  const [range, setRange] = useState<(typeof RANGES)[number]>('3M');
  const containerRef = useRef<HTMLDivElement>(null);
  const chartRef = useRef<IChartApi | null>(null);
  const candleRef = useRef<ISeriesApi<'Candlestick'> | null>(null);
  const volumeRef = useRef<ISeriesApi<'Histogram'> | null>(null);

  const { data: baseQuote, isLoading: quoteLoading, isError: quoteError } = useQuery({
    queryKey: ['quote', exchange, symbol],
    queryFn: () => fetchQuote(exchange, symbol),
    refetchInterval: 30_000,
  });

  const { data: bars, isLoading: historyLoading, isError: historyError } = useQuery({
    queryKey: ['history', exchange, symbol, range],
    queryFn: () => fetchHistory(exchange, symbol, range),
  });

  const liveQuote = useLiveQuote(exchange, symbol);
  const quote = liveQuote ?? baseQuote;

  useEffect(() => {
    const container = containerRef.current;
    if (!container || chartRef.current) return;
    const chart = createChart(container, {
      height: 380,
      layout: { background: { color: 'transparent' }, textColor: 'rgb(148,163,184)' },
      grid: {
        vertLines: { color: 'rgba(148,163,184,0.08)' },
        horzLines: { color: 'rgba(148,163,184,0.08)' },
      },
      timeScale: { timeVisible: false },
    });
    candleRef.current = chart.addSeries(CandlestickSeries, {
      upColor: '#10b981',
      downColor: '#ef4444',
      borderVisible: false,
      wickUpColor: '#10b981',
      wickDownColor: '#ef4444',
    });
    volumeRef.current = chart.addSeries(HistogramSeries, {
      priceFormat: { type: 'volume' },
      priceScaleId: 'volume',
    });
    chart.priceScale('volume').applyOptions({ scaleMargins: { top: 0.8, bottom: 0 } });
    chartRef.current = chart;
    return () => {
      chart.remove();
      chartRef.current = null;
      candleRef.current = null;
      volumeRef.current = null;
    };
  }, []);

  useEffect(() => {
    const candleSeries = candleRef.current;
    const volumeSeries = volumeRef.current;
    if (!candleSeries || !volumeSeries || !bars || bars.length === 0) return;
    candleSeries.setData(
      bars.map((bar: PriceBar) => ({
        time: toTime(bar.date),
        open: bar.open,
        high: bar.high,
        low: bar.low,
        close: bar.close,
      })),
    );
    volumeSeries.setData(
      bars.map((bar: PriceBar) => ({
        time: toTime(bar.date),
        value: bar.volume,
        color: bar.close >= bar.open ? 'rgba(16,185,129,0.4)' : 'rgba(239,68,68,0.4)',
      })),
    );
    chartRef.current?.timeScale().fitContent();
  }, [bars]);

  const quoteStats: Array<[string, string]> = [
    ['Open', formatPrice(quote?.open)],
    ['Day High', formatPrice(quote?.high)],
    ['Day Low', formatPrice(quote?.low)],
    ['Prev Close', formatPrice(quote?.previousClose)],
    ['VWAP', formatPrice(quote?.vwap)],
    ['Volume', formatVolume(quote?.volume)],
    ['Turnover', quote?.turnover === null || quote?.turnover === undefined ? '—' : formatVolume(quote.turnover)],
    ['Bid / Ask', quote?.bid && quote?.ask ? `${formatPrice(quote.bid)} / ${formatPrice(quote.ask)}` : '—'],
  ];

  return (
    <div className="space-y-6 p-6">
      <div>
        <Link
          to="/stocks"
          className="inline-flex items-center gap-1 text-sm text-muted-foreground hover:text-foreground"
        >
          <ArrowLeft className="h-4 w-4" /> All Stocks
        </Link>
        {quoteError ? (
          <p className="mt-4 text-sm text-red-500">
            Unable to load quote for {symbol}. Check the symbol and exchange.
          </p>
        ) : quoteLoading || !quote ? (
          <div className="mt-4 h-24 animate-pulse rounded-lg bg-muted" />
        ) : (
          <header className="mt-3 flex flex-wrap items-end justify-between gap-4">
            <div>
              <div className="flex items-center gap-2">
                <h1 className="text-2xl font-semibold">{quote.symbol}</h1>
                <span className="rounded bg-muted px-1.5 py-0.5 text-xs text-muted-foreground">
                  {quote.exchange}
                </span>
                <FreshnessBadge quote={quote} />
                {quote.stale && <span className="text-xs text-muted-foreground">stale</span>}
              </div>
              <p className="text-sm text-muted-foreground">{quote.companyName}</p>
            </div>
            <div className="text-right">
              <p className="text-3xl font-semibold">₹{formatPrice(quote.ltp)}</p>
              <p className={`text-sm font-medium ${changeColor(quote.changePercent)}`}>
                {quote.change !== null && quote.change >= 0 ? '+' : ''}
                {formatPrice(quote.change)} (
                {quote.changePercent !== null && quote.changePercent >= 0 ? '+' : ''}
                {quote.changePercent !== null ? quote.changePercent.toFixed(2) : '—'}%)
              </p>
              <p className="text-xs text-muted-foreground">
                via {quote.provider} · source{' '}
                {quote.sourceTimestamp
                  ? new Date(quote.sourceTimestamp).toLocaleTimeString('en-IN')
                  : '—'}{' '}
                · fetched {new Date(quote.retrievedAt).toLocaleTimeString('en-IN')}
              </p>
            </div>
          </header>
        )}
      </div>

      <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {quoteStats.map(([label, value]) => (
          <Card key={label}>
            <CardHeader>
              <CardTitle className="text-xs font-medium text-muted-foreground">{label}</CardTitle>
            </CardHeader>
            <CardContent>
              <p className="text-lg font-medium">{value}</p>
            </CardContent>
          </Card>
        ))}
      </div>

      <Card>
        <CardHeader className="flex flex-row items-center justify-between">
          <CardTitle className="text-sm">Price history (daily OHLCV)</CardTitle>
          <div className="flex gap-1">
            {RANGES.map((option) => (
              <Button
                key={option}
                variant={option === range ? 'default' : 'ghost'}
                size="sm"
                onClick={() => setRange(option)}
              >
                {option}
              </Button>
            ))}
          </div>
        </CardHeader>
        <CardContent>
          {historyError ? (
            <p className="text-sm text-red-500">Unable to load price history.</p>
          ) : historyLoading ? (
            <div className="h-[380px] animate-pulse rounded bg-muted" />
          ) : !bars || bars.length === 0 ? (
            <p className="py-20 text-center text-sm text-muted-foreground">
              No historical data available for this range yet.
            </p>
          ) : (
            <div ref={containerRef} className="w-full" />
          )}
        </CardContent>
      </Card>
    </div>
  );
}
