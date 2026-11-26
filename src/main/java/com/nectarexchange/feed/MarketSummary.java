package com.nectarexchange.feed;

import java.util.Set;

public record MarketSummary(
        String symbol,
        String description,
        String contractType,
        String leverage,
        String feeBadge,
        double markPrice,
        double change24hPct,
        double turnoverUsd,
        double oiValueUsd,
        double high24h,
        double low24h,
        double fundingRate,
        String tabType,
        Set<String> categories
) {}