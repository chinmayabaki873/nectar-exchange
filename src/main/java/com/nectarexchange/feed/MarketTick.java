package com.nectarexchange.feed;

import java.util.List;

public record MarketTick(
        String symbol,
        double markPrice,
        double change24hPct,
        double high24h,
        double low24h,
        double fundingRate,
        List<OrderBookLevel> asks,
        List<OrderBookLevel> bids
) {
    public record OrderBookLevel(double price, double size) {}
}