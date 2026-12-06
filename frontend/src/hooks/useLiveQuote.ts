import { useEffect, useRef, useState } from 'react';
import { Client, type IMessage } from '@stomp/stompjs';
import type { Quote } from '@/lib/marketApi';

const WS_URL = import.meta.env.VITE_WS_URL ?? `${window.location.protocol === 'https:' ? 'wss' : 'ws'}://${window.location.host}/ws`;

export function useLiveQuote(exchange: string | undefined, symbol: string | undefined) {
  const [liveQuote, setLiveQuote] = useState<Quote | null>(null);
  const clientRef = useRef<Client | null>(null);

  useEffect(() => {
    if (!exchange || !symbol) return;
    const topic = `/topic/quotes/${exchange}/${symbol}`;
    const client = new Client({
      brokerURL: WS_URL,
      reconnectDelay: 5000,
      onConnect: () => {
        client.subscribe(topic, (message: IMessage) => {
          try {
            setLiveQuote(JSON.parse(message.body) as Quote);
          } catch {
            // ignore malformed frames
          }
        });
      },
    });
    clientRef.current = client;
    client.activate();
    return () => {
      client.deactivate();
      clientRef.current = null;
    };
  }, [exchange, symbol]);

  return liveQuote;
}
