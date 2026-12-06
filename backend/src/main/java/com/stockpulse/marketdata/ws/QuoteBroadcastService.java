package com.stockpulse.marketdata.ws;

import com.stockpulse.marketdata.dto.MarketDataDtos.QuoteDto;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class QuoteBroadcastService {

    private final SimpMessagingTemplate messagingTemplate;

    public void publish(QuoteDto quote) {
        messagingTemplate.convertAndSend(topic(quote), quote);
    }

    private String topic(QuoteDto quote) {
        return "/topic/quotes/" + quote.exchange() + "/" + quote.symbol();
    }
}
