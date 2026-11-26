package com.nectarexchange.coach;

import com.nectarexchange.feed.DeltaMarketFeedService;
import com.nectarexchange.feed.MarketTick;
import com.nectarexchange.model.AppUser;
import com.nectarexchange.model.LearningProgress;
import com.nectarexchange.model.TradePosition;
import com.nectarexchange.service.PaperTradingService;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class OllamaCoachService {

    public record ChatMsg(String role, String content) {}

    private static final String OLLAMA_BASE = "http://localhost:11434";
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .build();
    private final ObjectMapper mapper = new ObjectMapper();
    private volatile String cachedModel = null;

    private final PaperTradingService tradingService;
    private final DeltaMarketFeedService feedService;
    private final TradingAcademyService academyService;

    private final Map<String, List<ChatMsg>> userHistories = new ConcurrentHashMap<>();

    public OllamaCoachService(PaperTradingService tradingService,
                              DeltaMarketFeedService feedService,
                              TradingAcademyService academyService) {
        this.tradingService = tradingService;
        this.feedService = feedService;
        this.academyService = academyService;
    }

    public void clearHistory(String email) {
        if (email != null) userHistories.remove(email.toLowerCase());
    }

    public String chatWithPortfolio(AppUser user, String userQuestion) {
        String email = user != null ? user.getEmail().toLowerCase() : "guest";
        String liveContext = buildLivePortfolioContext(user);

        String systemPrompt = """
                You are Nectar Buddy, an elite yet super friendly, encouraging AI trading copilot inside Nectar Exchange (a \u20B950,000 paper-trading clone of Delta Exchange India).
                Rules:
                - Be warm, clear, and practical like a smart trading mentor talking to a friend.
                - ALWAYS use the trader's REAL live numbers from the Context below (balance, open positions, PnL, missing Stop-Losses, fees+GST, academy progress).
                - Keep replies crisp (5-8 lines max) with bullet points when helpful.
                - Never encourage reckless 50x-100x gambling; teach 1-2% risk management, clean market structure, and fee awareness.

                LIVE TRADER & MARKET CONTEXT:
                """ + liveContext;

        List<ChatMsg> history = userHistories.computeIfAbsent(email, k -> Collections.synchronizedList(new ArrayList<>()));
        List<ChatMsg> messages = new ArrayList<>();
        messages.add(new ChatMsg("system", systemPrompt));
        synchronized (history) {
            int start = Math.max(0, history.size() - 8);
            messages.addAll(history.subList(start, history.size()));
        }
        messages.add(new ChatMsg("user", userQuestion));

        String reply = callOllama(messages);
        if (reply == null) {
            reply = smartLiveFallback(user, userQuestion);
        }

        synchronized (history) {
            history.add(new ChatMsg("user", userQuestion));
            history.add(new ChatMsg("assistant", reply));
            if (history.size() > 20) {
                history.subList(0, history.size() - 20).clear();
            }
        }
        return reply;
    }

    public String askCoach(String userQuestion, String contextInfo) {
        String systemPrompt = """
                You are Nectar Buddy, a warm, friendly, practical trading mentor inside Nectar Exchange.
                Explain trading concepts in plain English (4-6 sentences max) focused on risk management, structure, and discipline.
                Context: """ + contextInfo;

        List<ChatMsg> messages = List.of(
                new ChatMsg("system", systemPrompt),
                new ChatMsg("user", userQuestion)
        );
        String reply = callOllama(messages);
        return reply != null ? reply : "[Built-in Mentor — run `ollama serve` for live local LLM]\n" + fallbackAdvice(userQuestion, contextInfo);
    }

    public String reviewTrade(TradePosition pos) {
        if (pos == null) {
            return "Close at least one paper trade first, and I will break down your entry, leverage, fees, and risk management!";
        }
        String summary = String.format(
                "Symbol: %s, Side: %s, Leverage: %dx, Margin: \u20B9%s, Entry: $%s, Exit: $%s, Net PnL: \u20B9%s, Total Fees+GST: \u20B9%s, Status: %s, StopLoss Set: %s",
                pos.getSymbol(), pos.getSide(), pos.getLeverage(), pos.getMarginInr(),
                pos.getEntryPriceUsd(), pos.getExitPriceUsd(), pos.getRealizedPnlInr(),
                pos.getTotalChargesInr(), pos.getStatus(), pos.getStopLossUsd() != null ? "Yes" : "No"
        );
        return askCoach("Give me a friendly, honest post-mortem review of my last trade and 1 concrete thing to improve next time.", summary);
    }

    private String callOllama(List<ChatMsg> messages) {
        try {
            String model = detectModel();
            Map<String, Object> payload = Map.of(
                    "model", model,
                    "stream", false,
                    "messages", messages
            );
            String json = mapper.writeValueAsString(payload);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(OLLAMA_BASE + "/api/chat"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(35))
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                JsonNode root = mapper.readTree(resp.body());
                String content = root.path("message").path("content").asText("");
                if (!content.isBlank()) {
                    return content.trim();
                }
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String buildLivePortfolioContext(AppUser user) {
        StringBuilder sb = new StringBuilder();
        MarketTick btc = feedService.getLatest("BTCUSD");
        MarketTick eth = feedService.getLatest("ETHUSD");
        sb.append(String.format(Locale.US, "Live Prices: BTCUSD $%,.2f (%+.2f%%, Funding %.4f%%) | ETHUSD $%,.2f (%+.2f%%)\n",
                btc.markPrice(), btc.change24hPct(), btc.fundingRate(), eth.markPrice(), eth.change24hPct()));

        if (user == null) return sb.toString();

        sb.append("Trader: ").append(user.getFullName()).append(" | Virtual Balance: \u20B9").append(user.getVirtualBalanceInr()).append("\n");

        LearningProgress prog = academyService.getOrCreateProgress(user.getEmail());
        sb.append("30-Day Academy Mastery: ").append(prog.getMasteryPercent()).append("% (")
          .append(prog.getCompletedDays().size()).append("/30 days)\n");

        List<TradePosition> open = tradingService.getOpenPositions(user.getEmail());
        if (open.isEmpty()) {
            sb.append("Open Positions: None\n");
        } else {
            sb.append("Open Positions (").append(open.size()).append("):\n");
            for (TradePosition p : open) {
                double live = feedService.getLatest(p.getSymbol()).markPrice();
                BigDecimal uPnl = tradingService.calculateUnrealizedPnlInr(p, live);
                sb.append(String.format(" - %s %s %dx | Margin \u20B9%s | Entry $%s | Live $%.2f | Liq $%s | Unrealized PnL \u20B9%s | SL: %s\n",
                        p.getSymbol(), p.getSide(), p.getLeverage(), p.getMarginInr(), p.getEntryPriceUsd(),
                        live, p.getLiquidationPriceUsd(), uPnl, p.getStopLossUsd() != null ? "$" + p.getStopLossUsd() : "MISSING!"));
            }
        }

        List<TradePosition> closed = tradingService.getClosedHistory(user.getEmail());
        long wins = closed.stream().filter(p -> p.getRealizedPnlInr() != null && p.getRealizedPnlInr().compareTo(BigDecimal.ZERO) > 0).count();
        BigDecimal totalPnl = closed.stream().map(p -> p.getRealizedPnlInr() != null ? p.getRealizedPnlInr() : BigDecimal.ZERO).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalFees = closed.stream().map(TradePosition::getTotalChargesInr).reduce(BigDecimal.ZERO, BigDecimal::add);
        sb.append(String.format("Closed History: %d trades | Wins: %d | Net PnL: \u20B9%s | Total Fees+GST Paid: \u20B9%s\n",
                closed.size(), wins, totalPnl, totalFees));
        return sb.toString();
    }

    private String smartLiveFallback(AppUser user, String q) {
        String lower = q.toLowerCase();
        double bal = user != null ? user.getVirtualBalanceInr().doubleValue() : 50000.0;

        if (lower.contains("audit") || lower.contains("open")) {
            List<TradePosition> open = user != null ? tradingService.getOpenPositions(user.getEmail()) : List.of();
            if (open.isEmpty()) {
                return "You have no open positions right now—clean slate! Your virtual balance is \u20B9" + String.format("%,.2f", bal)
                        + ". Before opening your next trade, set a Stop-Loss and keep leverage at 5x-10x.";
            }
            StringBuilder sb = new StringBuilder("Here's your live position audit:\n");
            for (TradePosition p : open) {
                double live = feedService.getLatest(p.getSymbol()).markPrice();
                BigDecimal pnl = tradingService.calculateUnrealizedPnlInr(p, live);
                sb.append("• ").append(p.getSymbol()).append(" ").append(p.getSide()).append(" ").append(p.getLeverage())
                  .append("x | PnL: \u20B9").append(pnl);
                if (p.getStopLossUsd() == null) sb.append(" [WARNING: No Stop-Loss set!]");
                if (p.getLeverage() >= 25) sb.append(" [High leverage risk]");
                sb.append("\n");
            }
            return sb.toString().trim();
        }
        if (lower.contains("size") || lower.contains("safe") || lower.contains("1%")) {
            double risk1 = bal * 0.01;
            double risk2 = bal * 0.02;
            return String.format("Based on your live balance of \u20B9%,.2f:\n"
                    + "• 1%% Max Risk per trade: \u20B9%,.0f\n"
                    + "• 2%% Max Risk per trade: \u20B9%,.0f\n"
                    + "• Suggested Setup: Use \u20B9%,.0f margin at 5x-10x leverage with a Stop-Loss placed right below structure invalidation.",
                    bal, risk1, risk2, Math.min(5000.0, bal * 0.15));
        }
        if (lower.contains("btc")) {
            MarketTick btc = feedService.getLatest("BTCUSD");
            return String.format(Locale.US, "Live BTCUSD Brief:\n• Price: $%,.2f (%+.2f%% 24h)\n• 24h Range: $%,.2f - $%,.2f\n• Funding: %.4f%%\nTip: Wait for a pullback to a 15m Higher Low or key S/R zone instead of chasing green candles.",
                    btc.markPrice(), btc.change24hPct(), btc.low24h(), btc.high24h(), btc.fundingRate());
        }
        return "[Built-in Copilot — run `ollama serve` for full local LLM]\n" + fallbackAdvice(q, "Balance \u20B9" + bal);
    }

    private String detectModel() {
        if (cachedModel != null) return cachedModel;
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(OLLAMA_BASE + "/api/tags"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                JsonNode models = mapper.readTree(resp.body()).path("models");
                if (models.isArray() && models.size() > 0) {
                    cachedModel = models.get(0).path("name").asText("llama3.2");
                    return cachedModel;
                }
            }
        } catch (Exception ignored) {}
        return "llama3.2";
    }

    private String fallbackAdvice(String q, String ctx) {
        String lower = q.toLowerCase();
        if (lower.contains("leverage") || lower.contains("liq")) {
            return "Keep leverage between 5x and 10x while learning. At 50x leverage, a tiny 1.8% move liquidates you, and 0.05% notional taker fees eat 5% of your margin immediately.";
        }
        if (lower.contains("fee") || lower.contains("gst")) {
            return "Delta Exchange charges 0.05% Taker / 0.02% Maker on NOTIONAL VALUE (Margin x Leverage) plus 18% GST. Lower leverage drastically cuts fee drag.";
        }
        if (lower.contains("quiz")) {
            return "Pop Quiz: If you use \u20B95,000 margin at 10x leverage with a 0.05% Taker fee, what is your Notional Value and Entry Fee (before GST)? Reply with your answer!";
        }
        return "Focus on clean structure: define your Stop-Loss first, keep leverage <= 10x, and risk max 1-2% of your capital per trade.";
    }

    public Map<String, String> getCoachingNotes() {
        Map<String, String> notes = new LinkedHashMap<>();
        notes.put("1. The 1-2% Risk Rule",
                "With \u20B950,000 virtual capital, never risk more than \u20B9500 to \u20B91,000 on a single trade.\n"
                + "• Decide your Stop-Loss level on the chart FIRST.\n"
                + "• Surviving 10 losses in a row is what separates disciplined traders from gamblers.");
        notes.put("2. Leverage & Liquidation Math",
                "• 5x Leverage  -> Liquidated at ~18% adverse move.\n"
                + "• 20x Leverage -> Liquidated at ~4.5% adverse move.\n"
                + "• 50x Leverage -> Liquidated at ~1.8% adverse move.");
        notes.put("3. Real Fees & 18% GST Drag",
                "Fees are charged on NOTIONAL VALUE (Margin x Leverage):\n"
                + "• \u20B95,000 margin at 20x = \u20B91,00,000 notional -> \u20B959 entry + \u20B959 exit = \u20B9118 round-trip.");
        notes.put("4. Reading RSI, EMA & Funding",
                "• EMA 9 / EMA 21: Favor Longs above both EMAs, Shorts below.\n"
                + "• RSI (14): >70 overbought, <30 oversold.\n"
                + "• Positive funding means Longs pay Shorts every 8h.");
        return notes;
    }
}