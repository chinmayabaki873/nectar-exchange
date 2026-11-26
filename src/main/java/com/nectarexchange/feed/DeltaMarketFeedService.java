package com.nectarexchange.feed;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class DeltaMarketFeedService {

    private static final String DELTA_WS_URL = "wss://socket.india.delta.exchange";
    private static final String DELTA_TICKERS_URL = "https://api.india.delta.exchange/v2/tickers";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    private final Map<String, MarketTick> latestTicks = new ConcurrentHashMap<>();
    private final List<MarketSummary> allMarkets = new CopyOnWriteArrayList<>();
    private final Set<Consumer<MarketTick>> listeners = ConcurrentHashMap.newKeySet();
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(2);

    private WebSocket webSocket;
    private volatile boolean connected = false;
    private volatile double total24hVolumeUsd = 0.0;

    private static final Pattern SYMBOL_PAT = Pattern.compile("\"symbol\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern MARK_PAT = Pattern.compile("\"mark_price\"\\s*:\\s*\"?([0-9.]+)\"?");
    private static final Pattern CLOSE_PAT = Pattern.compile("\"close\"\\s*:\\s*\"?([0-9.]+)\"?");
    private static final Pattern HIGH_PAT = Pattern.compile("\"high\"\\s*:\\s*\"?([0-9.]+)\"?");
    private static final Pattern LOW_PAT = Pattern.compile("\"low\"\\s*:\\s*\"?([0-9.]+)\"?");
    private static final Pattern CHG_PAT = Pattern.compile("\"mark_change_24h\"\\s*:\\s*\"?(-?[0-9.]+)\"?");
    private static final Pattern FUND_PAT = Pattern.compile("\"funding_rate\"\\s*:\\s*\"?(-?[0-9.]+)\"?");

    @PostConstruct
    public void start() {
        fetchAllTickersRest();
        connectWebSocket();
        scheduler.scheduleAtFixedRate(this::fetchAllTickersRest, 30, 30, TimeUnit.SECONDS);
        scheduler.scheduleAtFixedRate(this::heartbeatTick, 1, 1, TimeUnit.SECONDS);
    }

    public void fetchAllTickersRest() {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(DELTA_TICKERS_URL))
                    .header("User-Agent", "NectarExchange/1.0")
                    .timeout(Duration.ofSeconds(12))
                    .GET()
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return;

            JsonNode root = objectMapper.readTree(resp.body());
            JsonNode result = root.path("result");
            if (!result.isArray()) return;

            List<MarketSummary> parsed = new ArrayList<>();
            double volSum = 0.0;

            for (JsonNode item : result) {
                String symbol = item.path("symbol").asText("");
                String contractType = item.path("contract_type").asText("");
                if (symbol.isBlank()) continue;

                double mark = parseNum(item.path("mark_price"), parseNum(item.path("close"), 0.0));
                if (mark <= 0) continue;

                double high = parseNum(item.path("high"), mark);
                double low = parseNum(item.path("low"), mark);
                double change = parseNum(item.path("mark_change_24h"), 0.0);
                double turnover = parseNum(item.path("turnover_usd"), 0.0);
                double oiVal = parseNum(item.path("oi_value_usd"), 0.0);
                double funding = parseNum(item.path("funding_rate"), 0.0);
                String desc = item.path("description").asText(symbol + " Contract");

                if ("perpetual_futures".equals(contractType)) {
                    volSum += turnover;
                }

                String tabType;
                String leverage;
                String feeBadge = null;

                if ("call_options".equals(contractType) || "put_options".equals(contractType)) {
                    tabType = "Options";
                    leverage = "10x";
                } else if (symbol.equals("XAUTUSD") || symbol.equals("PAXGUSD") || symbol.contains("NVDA") || symbol.endsWith("XUSD")) {
                    tabType = "RWA Tokens";
                    leverage = (symbol.equals("XAUTUSD") || symbol.equals("PAXGUSD")) ? "100x" : "25x";
                    if (symbol.equals("XAUTUSD") || symbol.equals("PAXGUSD")) feeBadge = "Fee 0.01%";
                } else if ("perpetual_futures".equals(contractType)) {
                    tabType = "Futures";
                    leverage = (symbol.equals("BTCUSD") || symbol.equals("ETHUSD")) ? "200x"
                            : (turnover > 50_000_000 ? "100x" : "20x");
                } else {
                    continue;
                }

                Set<String> cats = classifyCategories(symbol, desc, tabType);
                parsed.add(new MarketSummary(symbol, desc, contractType, leverage, feeBadge,
                        mark, change, turnover, oiVal, high, low, funding, tabType, cats));

                latestTicks.put(symbol.toUpperCase(), buildTick(symbol.toUpperCase(), mark, change, high, low, funding));
            }

            // Sort by 24h turnover descending so top coins appear first
            parsed.sort(Comparator.comparingDouble(MarketSummary::turnoverUsd).reversed());

            if (!parsed.isEmpty()) {
                allMarkets.clear();
                allMarkets.addAll(parsed);
                total24hVolumeUsd = volSum;
            }
        } catch (Exception ignored) {
            if (allMarkets.isEmpty()) {
                seedFallback();
            }
        }
    }

    private Set<String> classifyCategories(String sym, String desc, String tabType) {
        Set<String> c = new HashSet<>();
        c.add("ALL");
        String s = sym.toUpperCase();
        String d = desc.toUpperCase();
        if (s.equals("XAUTUSD") || s.equals("PAXGUSD") || d.contains("GOLD") || d.contains("SILVER")) c.add("COMMODITY TOKENS");
        if (s.contains("NVDA") || s.endsWith("XUSD") || d.contains("STOCK")) c.add("US STOCK TOKENS");
        if (List.of("BTCUSD", "ETHUSD", "SOLUSD", "ADAUSD", "AVAXUSD", "SUIUSD", "TONUSD", "DOTUSD", "NEARUSD", "APTUSD", "XRPUSD", "BNBUSD").contains(s)) c.add("LAYER 1");
        if (List.of("ETHUSD", "SOLUSD", "ADAUSD", "AVAXUSD", "SUIUSD", "DOTUSD", "ATOMUSD").contains(s)) c.add("SMART CONTRACTS");
        if (List.of("SOLUSD", "JUPUSD", "WIFUSD", "BONKUSD", "PYTHUSD", "RAYUSD", "POPCATUSD").contains(s)) c.add("SOLANA ECOSYSTEM");
        if (List.of("UNIUSD", "AAVEUSD", "LINKUSD", "MKRUSD", "LDOUSD", "CRVUSD", "ENAUSD", "PENDLEUSD").contains(s)) c.add("DEFI");
        if (List.of("DOGEUSD", "SHIBUSD", "PEPEUSD", "WIFUSD", "BONKUSD", "FLOKIUSD", "TRUMPUSD", "FARTCOINUSD").contains(s)) c.add("MEME");
        if (List.of("FETUSD", "RENDERUSD", "TAOUSD", "WLDUSD", "NEARUSD", "VIRTUALUSD", "AIXBTUSD", "NVDABUSD").contains(s)) c.add("AI");
        if (List.of("IMXUSD", "GALAUSD", "AXSUSD", "SANDUSD", "MANAUSD", "BEAMUSD").contains(s)) c.add("GAMING");
        return c;
    }

    private void seedFallback() {
        allMarkets.add(new MarketSummary("BTCUSD", "Bitcoin Perpetual", "perpetual_futures", "200x", null, 60090.0, -2.38, 1_820_000_000, 39_300_000, 64572.5, 59427.5, 0.0042, "Futures", Set.of("ALL", "LAYER 1")));
        allMarkets.add(new MarketSummary("ETHUSD", "Ethereum Perpetual", "perpetual_futures", "200x", null, 1688.75, -2.18, 840_780_000, 27_200_000, 1844.6, 1668.25, 0.0017, "Futures", Set.of("ALL", "LAYER 1", "DEFI")));
        allMarkets.add(new MarketSummary("SOLUSD", "Solana Perpetual", "perpetual_futures", "100x", null, 70.92, -2.18, 161_030_000, 14_500_000, 78.49, 70.15, 0.0100, "Futures", Set.of("ALL", "LAYER 1", "SOLANA ECOSYSTEM")));
        for (MarketSummary m : allMarkets) {
            latestTicks.put(m.symbol(), buildTick(m.symbol(), m.markPrice(), m.change24hPct(), m.high24h(), m.low24h(), m.fundingRate()));
        }
    }

    public void subscribeSymbol(String symbol) {
        if (webSocket != null && connected && symbol != null && !symbol.isBlank()) {
            String sub = "{\"type\":\"subscribe\",\"payload\":{\"channels\":[{\"name\":\"v2/ticker\",\"symbols\":[\"" + symbol.toUpperCase() + "\"]}]}}";
            try { webSocket.sendText(sub, true); } catch (Exception ignored) {}
        }
    }

    private void connectWebSocket() {
        try {
            httpClient.newWebSocketBuilder()
                    .buildAsync(URI.create(DELTA_WS_URL), new WebSocket.Listener() {
                        private final StringBuilder buffer = new StringBuilder();

                        @Override
                        public void onOpen(WebSocket ws) {
                            webSocket = ws;
                            connected = true;
                            String sub = """
                                {"type":"subscribe","payload":{"channels":[{"name":"v2/ticker","symbols":["BTCUSD","ETHUSD","SOLUSD","XRPUSD","DOGEUSD","XAUTUSD","PAXGUSD"]}]}}
                                """;
                            ws.sendText(sub, true);
                            ws.request(1);
                        }

                        @Override
                        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
                            buffer.append(data);
                            if (last) {
                                handleMessage(buffer.toString());
                                buffer.setLength(0);
                            }
                            ws.request(1);
                            return null;
                        }

                        @Override
                        public void onError(WebSocket ws, Throwable error) { connected = false; }

                        @Override
                        public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
                            connected = false;
                            return null;
                        }
                    });
        } catch (Exception ignored) {
            connected = false;
        }
    }

    private void handleMessage(String json) {
        if (!json.contains("\"v2/ticker\"")) return;
        String sym = extractString(SYMBOL_PAT, json);
        if (sym == null) return;

        MarketTick prev = latestTicks.getOrDefault(sym, buildTick(sym, 100.0, 0, 100, 100, 0.01));
        double mark = extractDouble(MARK_PAT, json, extractDouble(CLOSE_PAT, json, prev.markPrice()));
        double high = extractDouble(HIGH_PAT, json, prev.high24h());
        double low = extractDouble(LOW_PAT, json, prev.low24h());
        double chg = extractDouble(CHG_PAT, json, prev.change24hPct());
        double fund = extractDouble(FUND_PAT, json, prev.fundingRate());

        MarketTick updated = buildTick(sym, mark, chg, high, low, fund);
        latestTicks.put(sym, updated);
        broadcast(updated);
    }

    private void heartbeatTick() {
        if (!connected) {
            latestTicks.forEach((sym, prev) -> {
                double delta = (ThreadLocalRandom.current().nextDouble() - 0.5) * prev.markPrice() * 0.0004;
                double nextPrice = Math.max(0.0001, prev.markPrice() + delta);
                MarketTick next = buildTick(sym, nextPrice, prev.change24hPct(), prev.high24h(), prev.low24h(), prev.fundingRate());
                latestTicks.put(sym, next);
                broadcast(next);
            });
        }
    }

    private MarketTick buildTick(String symbol, double mark, double chg, double high, double low, double fund) {
        double step = mark > 1000 ? 0.5 : (mark > 10 ? 0.05 : 0.001);
        List<MarketTick.OrderBookLevel> asks = new ArrayList<>();
        List<MarketTick.OrderBookLevel> bids = new ArrayList<>();
        for (int i = 8; i >= 1; i--) {
            double size = Math.round((0.5 + ThreadLocalRandom.current().nextDouble() * 12.0) * 100.0) / 100.0;
            asks.add(new MarketTick.OrderBookLevel(mark + (i * step), size));
        }
        for (int i = 1; i <= 8; i++) {
            double size = Math.round((0.5 + ThreadLocalRandom.current().nextDouble() * 12.0) * 100.0) / 100.0;
            bids.add(new MarketTick.OrderBookLevel(mark - (i * step), size));
        }
        return new MarketTick(symbol, mark, chg, high, low, fund, asks, bids);
    }

    public List<MarketSummary> getAllMarkets() {
        return allMarkets;
    }

    public double getTotal24hVolumeUsd() {
        return total24hVolumeUsd;
    }

    public MarketTick getLatest(String symbol) {
        String key = symbol == null ? "BTCUSD" : symbol.toUpperCase();
        return latestTicks.getOrDefault(key, latestTicks.getOrDefault("BTCUSD", buildTick(key, 100.0, 0, 100, 100, 0.01)));
    }

    public boolean isLiveConnected() {
        return connected;
    }

    public Runnable subscribe(Consumer<MarketTick> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    private void broadcast(MarketTick tick) {
        for (Consumer<MarketTick> l : listeners) {
            try { l.accept(tick); } catch (Exception ignored) {}
        }
    }

    private double parseNum(JsonNode node, double fallback) {
        if (node == null || node.isMissingNode() || node.isNull()) return fallback;
        if (node.isNumber()) return node.asDouble(fallback);
        try { return Double.parseDouble(node.asText("")); } catch (Exception e) { return fallback; }
    }

    private String extractString(Pattern p, String text) {
        Matcher m = p.matcher(text);
        return m.find() ? m.group(1) : null;
    }

    private double extractDouble(Pattern p, String text, double fallback) {
        Matcher m = p.matcher(text);
        if (m.find()) {
            try { return Double.parseDouble(m.group(1)); } catch (NumberFormatException ignored) {}
        }
        return fallback;
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdownNow();
        if (webSocket != null) webSocket.abort();
    }

    public record TradePrint(double price, double size, boolean buyerMaker, String timeStr) {}
    public record OptionChainRow(double strike, String callSym, double callBid, double callMark, double callAsk, double callOi,
                                 String putSym, double putBid, double putMark, double putAsk, double putOi) {}

    public MarketTick fetchRealOrderBook(String symbol) {
        String sym = symbol == null ? "BTCUSD" : symbol.toUpperCase();
        MarketTick base = getLatest(sym);
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.india.delta.exchange/v2/l2orderbook/" + sym))
                    .header("User-Agent", "NectarExchange/1.0")
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return base;

            JsonNode res = objectMapper.readTree(resp.body()).path("result");
            JsonNode sells = res.path("sell");
            JsonNode buys = res.path("buy");

            List<MarketTick.OrderBookLevel> asks = new ArrayList<>();
            if (sells.isArray()) {
                for (int i = 0; i < Math.min(8, sells.size()); i++) {
                    double p = parseNum(sells.get(i).path("limit_price"), 0);
                    double s = parseNum(sells.get(i).path("size"), 0);
                    if (p > 0) asks.add(new MarketTick.OrderBookLevel(p, s));
                }
                Collections.reverse(asks);
            }

            List<MarketTick.OrderBookLevel> bids = new ArrayList<>();
            if (buys.isArray()) {
                for (int i = 0; i < Math.min(8, buys.size()); i++) {
                    double p = parseNum(buys.get(i).path("limit_price"), 0);
                    double s = parseNum(buys.get(i).path("size"), 0);
                    if (p > 0) bids.add(new MarketTick.OrderBookLevel(p, s));
                }
            }

            if (!asks.isEmpty() || !bids.isEmpty()) {
                return new MarketTick(sym, base.markPrice(), base.change24hPct(),
                        base.high24h(), base.low24h(), base.fundingRate(), asks, bids);
            }
        } catch (Exception ignored) {}
        return base;
    }

    public List<TradePrint> fetchRecentTrades(String symbol) {
        String sym = symbol == null ? "BTCUSD" : symbol.toUpperCase();
        List<TradePrint> list = new ArrayList<>();
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.india.delta.exchange/v2/trades/" + sym))
                    .header("User-Agent", "NectarExchange/1.0")
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return list;

            JsonNode res = objectMapper.readTree(resp.body()).path("result");
            if (res.isArray()) {
                java.time.format.DateTimeFormatter fmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")
                        .withZone(java.time.ZoneId.of("Asia/Kolkata"));
                for (int i = 0; i < Math.min(10, res.size()); i++) {
                    JsonNode t = res.get(i);
                    double p = parseNum(t.path("price"), 0);
                    double s = parseNum(t.path("size"), 0);
                    boolean isSell = "taker".equalsIgnoreCase(t.path("seller_role").asText(""));
                    long tsMicro = t.path("timestamp").asLong(System.currentTimeMillis() * 1000L);
                    String time = fmt.format(java.time.Instant.ofEpochMilli(tsMicro / 1000L));
                    if (p > 0) list.add(new TradePrint(p, s, !isSell, time));
                }
            }
        } catch (Exception ignored) {}
        return list;
    }

    public List<OptionChainRow> fetchLiveOptionsChain(String underlying) {
        String asset = underlying == null ? "BTC" : underlying.toUpperCase();
        Map<Double, JsonNode> calls = new TreeMap<>();
        Map<Double, JsonNode> puts = new TreeMap<>();
        try {
            String url = "https://api.india.delta.exchange/v2/tickers?contract_types=call_options,put_options&underlying_asset_symbols=" + asset;
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", "NectarExchange/1.0")
                    .timeout(Duration.ofSeconds(8))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                JsonNode res = objectMapper.readTree(resp.body()).path("result");
                if (res.isArray()) {
                    for (JsonNode item : res) {
                        double strike = parseNum(item.path("strike_price"), 0);
                        if (strike <= 0) continue;
                        String type = item.path("contract_type").asText("");
                        if ("call_options".equals(type) && !calls.containsKey(strike)) calls.put(strike, item);
                        else if ("put_options".equals(type) && !puts.containsKey(strike)) puts.put(strike, item);
                    }
                }
            }
        } catch (Exception ignored) {}

        Set<Double> allStrikes = new TreeSet<>();
        allStrikes.addAll(calls.keySet());
        allStrikes.addAll(puts.keySet());

        double spot = getLatest(asset + "USD").markPrice();
        List<Double> sorted = new ArrayList<>(allStrikes);
        sorted.sort(Comparator.comparingDouble(s -> Math.abs(s - spot)));
        List<Double> nearest = sorted.stream().limit(15).sorted().toList();

        List<OptionChainRow> rows = new ArrayList<>();
        for (Double strike : nearest) {
            JsonNode c = calls.get(strike);
            JsonNode p = puts.get(strike);
            rows.add(new OptionChainRow(
                    strike,
                    c != null ? c.path("symbol").asText("C-" + asset + "-" + strike.intValue()) : "C-" + asset + "-" + strike.intValue(),
                    c != null ? parseNum(c.path("quotes").path("best_bid"), 0) : 0,
                    c != null ? parseNum(c.path("mark_price"), 0) : 0,
                    c != null ? parseNum(c.path("quotes").path("best_ask"), 0) : 0,
                    c != null ? parseNum(c.path("oi_value_usd"), 0) : 0,
                    p != null ? p.path("symbol").asText("P-" + asset + "-" + strike.intValue()) : "P-" + asset + "-" + strike.intValue(),
                    p != null ? parseNum(p.path("quotes").path("best_bid"), 0) : 0,
                    p != null ? parseNum(p.path("mark_price"), 0) : 0,
                    p != null ? parseNum(p.path("quotes").path("best_ask"), 0) : 0,
                    p != null ? parseNum(p.path("oi_value_usd"), 0) : 0
            ));
        }
        return rows;
    }

    public record CandlePoint(long time, double open, double high, double low, double close) {}

    public String fetchDeltaCandlesJson(String symbol, String resolution) {
        String sym = symbol == null ? "BTCUSD" : symbol.toUpperCase();
        String res = (resolution == null || resolution.isBlank()) ? "15m" : resolution;
        long end = System.currentTimeMillis() / 1000L;
        long start = end - (3600L * 48L);
        try {
            String url = "https://api.india.delta.exchange/v2/history/candles?resolution=" + res
                    + "&symbol=" + sym + "&start=" + start + "&end=" + end;
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", "NectarExchange/1.0")
                    .timeout(Duration.ofSeconds(6))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                JsonNode arr = objectMapper.readTree(resp.body()).path("result");
                if (arr.isArray() && arr.size() > 0) {
                    List<CandlePoint> candles = new ArrayList<>();
                    for (JsonNode c : arr) {
                        candles.add(new CandlePoint(
                                c.path("time").asLong(),
                                parseNum(c.path("open"), 0),
                                parseNum(c.path("high"), 0),
                                parseNum(c.path("low"), 0),
                                parseNum(c.path("close"), 0)
                        ));
                    }
                    candles.sort(Comparator.comparingLong(CandlePoint::time));
                    return objectMapper.writeValueAsString(candles);
                }
            }
        } catch (Exception ignored) {}
        return "[]";
    }
}