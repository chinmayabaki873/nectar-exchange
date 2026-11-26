package com.nectarexchange.coach;

import com.nectarexchange.model.LearningProgress;
import com.nectarexchange.repository.LearningProgressRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class TradingAcademyService {

    public record QuizQuestion(String prompt, List<String> options, int correctIndex, String explanation) {}
    public record DayLesson(int day, String weekLabel, String title, String lessonBody,
                            String mission, List<QuizQuestion> quiz) {}

    private final LearningProgressRepository progressRepo;
    private final List<DayLesson> curriculum = new ArrayList<>();

    public TradingAcademyService(LearningProgressRepository progressRepo) {
        this.progressRepo = progressRepo;
        build30DayCurriculum();
    }

    public List<DayLesson> getCurriculum() {
        return curriculum;
    }

    public DayLesson getDay(int day) {
        return curriculum.stream().filter(d -> d.day() == day).findFirst().orElse(curriculum.get(0));
    }

    @Transactional
    public LearningProgress getOrCreateProgress(String email) {
        return progressRepo.findByUserEmailIgnoreCase(email)
                .orElseGet(() -> progressRepo.save(new LearningProgress(email.toLowerCase())));
    }

    @Transactional
    public LearningProgress completeDay(String email, int day) {
        LearningProgress p = getOrCreateProgress(email);
        p.markDayCompleted(day);
        return progressRepo.save(p);
    }

    private void build30DayCurriculum() {
        // WEEK 1: Foundations & Exchange Mechanics (Days 1-7)
        addDay(1, "Week 1: Foundations", "How Perpetual Futures Work",
                "Unlike spot crypto, Perpetual Futures let you profit whether price goes UP (Long) or DOWN (Short) without owning the coin, and they never expire.",
                "Open /trade/BTCUSD and switch between Buy/Long and Sell/Short tabs.",
                List.of(
                        new QuizQuestion("If you expect BTCUSD to drop, which position should you open?",
                                List.of("Buy / Long", "Sell / Short", "Hold Spot"), 1,
                                "Going Short profits when the market price falls below your entry price."),
                        new QuizQuestion("Do Perpetual Futures have an expiry date?",
                                List.of("Yes, every Friday", "No, they never expire", "Only monthly"), 1,
                                "Perpetuals stay open as long as you maintain enough margin."),
                        new QuizQuestion("What keeps Perpetual prices close to the Spot price?",
                                List.of("Funding Rate", "GST", "Candlesticks"), 0,
                                "The Funding Rate transfers small payments between Longs and Shorts every 8 hours.")
                ));

        addDay(2, "Week 1: Foundations", "Reading the Order Book & Spread",
                "Red prices at the top are Asks (sellers waiting to sell higher). Green prices at the bottom are Bids (buyers waiting to buy lower). The gap between them is the Spread.",
                "Watch the live BTCUSD Order Book on /trade/BTCUSD for 30 seconds.",
                List.of(
                        new QuizQuestion("What do the GREEN rows in the Order Book represent?",
                                List.of("Sellers (Asks)", "Buyers (Bids)", "Liquidations"), 1,
                                "Green rows are Bids—traders waiting to buy at lower prices."),
                        new QuizQuestion("A very tight spread means the market has:",
                                List.of("High liquidity", "Zero buyers", "High GST"), 0,
                                "Tight spreads mean lots of active buyers and sellers, giving you better fills."),
                        new QuizQuestion("When you place a Market Buy, whose orders do you fill?",
                                List.of("The lowest Red Ask", "The lowest Green Bid", "Random price"), 0,
                                "A Market Buy instantly buys from the cheapest available seller (lowest Ask).")
                ));

        addDay(3, "Week 1: Foundations", "Candlesticks: Open, High, Low, Close",
                "Every candle tells a battle story. The body shows Open to Close; the wicks (shadows) show rejected highs and lows. Long bottom wicks show strong buying rejection.",
                "Switch the TradingView chart to 15m and spot a candle with a long bottom wick.",
                List.of(
                        new QuizQuestion("A long lower wick at a support level usually signals:",
                                List.of("Strong buyer rejection", "Zero volume", "Guaranteed crash"), 0,
                                "Sellers pushed price down, but buyers stepped in aggressively and pushed it back up."),
                        new QuizQuestion("In a green (bullish) candle, where is the Close?",
                                List.of("Bottom of the body", "Top of the body", "Tip of the bottom wick"), 1,
                                "Bullish candles close higher than they opened, so the Close is at the top of the body."),
                        new QuizQuestion("A Doji candle (tiny body, long wicks) represents:",
                                List.of("Market indecision", "Strongest trend", "Exchange outage"), 0,
                                "Dojis show buyers and sellers fought to a draw—often a warning before a reversal.")
                ));

        addDay(4, "Week 1: Foundations", "Market vs Limit Orders",
                "Market orders execute immediately at the best available price (Taker fee: 0.05%). Limit orders wait on the book for your exact price (Maker fee: 0.02%).",
                "Check the fee preview on /trade/BTCUSD for a \u20B95,000 margin trade.",
                List.of(
                        new QuizQuestion("Which order type pays the lower Maker fee (0.02%)?",
                                List.of("Market Order", "Limit Order", "Liquidation"), 1,
                                "Limit orders add liquidity to the order book, so exchanges reward you with lower fees."),
                        new QuizQuestion("When is a Market order best used?",
                                List.of("When you need instant entry/exit", "When you want zero fees", "Never"), 0,
                                "Market orders guarantee immediate execution during fast moves or emergencies."),
                        new QuizQuestion("What is slippage?",
                                List.of("Difference between expected and actual fill price", "A chart indicator", "A bonus"), 0,
                                "Large market orders can eat through multiple order book levels, causing slippage.")
                ));

        addDay(5, "Week 1: Foundations", "Real Fees & 18% GST Drag",
                "Fees are charged on NOTIONAL VALUE (Margin x Leverage), not just your margin! Plus 18% GST on the fee. Over-trading at 50x leverage will bleed your account in fees alone.",
                "Open and close one small 5x trade (\u20B91,000 margin) and check the exact Fee + GST in Order History.",
                List.of(
                        new QuizQuestion("If you use \u20B95,000 margin at 20x leverage, what is your Notional Value?",
                                List.of("\u20B95,000", "\u20B91,00,000", "\u20B920,000"), 1,
                                "Notional = Margin (\u20B95,000) x Leverage (20) = \u20B91,00,000."),
                        new QuizQuestion("Are trading fees charged on entry only, or both entry and exit?",
                                List.of("Entry only", "Exit only", "Both entry and exit"), 2,
                                "Every round-trip trade pays a fee on opening AND closing, plus 18% GST."),
                        new QuizQuestion("How do Gold/Silver tokens (XAUT/PAXG) compare in fees?",
                                List.of("Lower at 0.01%", "Higher at 1%", "Same 0.5%"), 0,
                                "Gold/Silver RWA tokens have a reduced 0.01% fee rate.")
                ));

        addDay(6, "Week 1: Foundations", "Isolated vs Cross Margin",
                "Isolated Margin locks only the margin you put into that single trade—if liquidated, the rest of your \u20B950,000 is safe. Cross Margin risks your entire wallet balance.",
                "Verify Nectar Exchange uses Isolated Margin on /trade/BTCUSD.",
                List.of(
                        new QuizQuestion("Which margin mode is safest for beginners?",
                                List.of("Isolated Margin", "Cross Margin", "No Margin"), 0,
                                "Isolated Margin caps your maximum possible loss to the margin allocated to that one trade."),
                        new QuizQuestion("In Cross Margin, if one trade goes deeply negative:",
                                List.of("It can drain your entire \u20B950,000 wallet", "It stops at \u20B9100", "It cancels fees"), 0,
                                "Cross Margin pulls all available wallet funds to prevent liquidation—dangerous without a Stop-Loss."),
                        new QuizQuestion("Does Isolated Margin replace the need for a Stop-Loss?",
                                List.of("Yes", "No, you should still use a Stop-Loss", "Only on weekends"), 1,
                                "Never let a trade hit liquidation; a Stop-Loss saves most of your margin.")
                ));

        addDay(7, "Week 1: Foundations", "Week 1 Checkpoint: Your First Disciplined Trade",
                "Combine everything from Week 1: pick a liquid pair (BTCUSD/ETHUSD), use low leverage (5x), set a Stop-Loss, and review the fee impact.",
                "Execute a 5x trade on ETHUSD with a Stop-Loss and Take-Profit set.",
                List.of(
                        new QuizQuestion("Before clicking Buy/Long, what must you define FIRST?",
                                List.of("Your Stop-Loss & max \u20B9 risk", "How much profit you dream of", "Twitter sentiment"), 0,
                                "Professionals always define their exit/risk before entering."),
                        new QuizQuestion("Why is 5x leverage better than 50x for learning?",
                                List.of("Wider liquidation buffer & 10x lower fee drag", "Faster liquidation", "Higher GST"), 0,
                                "Lower leverage gives your trade room to breathe and keeps fees tiny."),
                        new QuizQuestion("Where can you check your Win Rate and Total Fees paid?",
                                List.of("Markets -> Analytics tab", "Order Book", "Logout button"), 0,
                                "The Analytics tab tracks your closed trades, win rate, net PnL, and total charges.")
                ));

        // WEEK 2: Market Structure & Price Action (Days 8-14)
        String[] w2Titles = {
                "Uptrends: Higher Highs & Higher Lows",
                "Downtrends: Lower Highs & Lower Lows",
                "Break of Structure (BOS) vs Change of Character (CHoCH)",
                "Support & Resistance Zones (Not Lines)",
                "Supply & Demand Zones",
                "Liquidity Sweeps & Stop Hunts",
                "Week 2 Checkpoint: Trading With Structure"
        };
        String[] w2Bodies = {
                "An uptrend is confirmed when price prints Higher Highs (HH) and Higher Lows (HL). The highest-probability Long entries happen on pullbacks to a Higher Low—not chasing the top.",
                "A downtrend prints Lower Highs (LH) and Lower Lows (LL). Avoid 'catching a falling knife' by longing a strong downtrend; instead, look for Short setups at Lower Highs.",
                "BOS (Break of Structure) confirms trend continuation. CHoCH (Change of Character) is the FIRST sign a trend may be reversing (e.g., an uptrend breaking its most recent Higher Low).",
                "Support and Resistance are ZONES, not razor-thin lines. When a strong resistance breaks, it often flips into new support (S/R Flip)—a classic retest entry.",
                "Demand zones are areas where aggressive institutional buying launched price upward. Supply zones are where heavy selling dropped price. Price often reacts sharply when revisiting them.",
                "Big players often push price briefly below obvious support to trigger retail Stop-Losses (a Liquidity Sweep), then violently reverse upward. Wait for the candle close back inside the zone.",
                "Structure is king: identify the 1H/4H trend direction first, mark your key S/R zones, and only take 15m entries aligned with the higher-timeframe structure."
        };
        for (int i = 0; i < 7; i++) {
            int day = 8 + i;
            addDay(day, "Week 2: Market Structure", w2Titles[i], w2Bodies[i],
                    "Open /trade/BTCUSD on the 15m chart and identify today's structure pattern.",
                    List.of(
                            new QuizQuestion("In a healthy uptrend, where is the safest place to look for a Long?",
                                    List.of("Pullback to a Higher Low", "After 5 huge green candles at the top", "Randomly"), 0,
                                    "Buying at a Higher Low gives you a tight Stop-Loss and strong Risk-to-Reward."),
                            new QuizQuestion("What does a Change of Character (CHoCH) signal?",
                                    List.of("Potential trend reversal", "Zero fees", "Guaranteed continuation"), 0,
                                    "CHoCH warns that the current trend's momentum has broken."),
                            new QuizQuestion("How do you avoid getting trapped by a fakeout / liquidity sweep?",
                                    List.of("Wait for a candle close & retest", "Use 100x leverage", "Remove your Stop-Loss"), 0,
                                    "Waiting for the candle close filters out most stop-hunt wicks.")
                    ));
        }

        // WEEK 3: Risk Management, Leverage & Psychology (Days 15-21)
        String[] w3Titles = {
                "The 1-2% Risk Rule (Survival Math)",
                "Risk-to-Reward Ratio (1:2 & 1:3)",
                "Leverage & Liquidation Distance",
                "Where to Place a Smart Stop-Loss",
                "Scaling Out & Trailing Take-Profit",
                "Revenge Trading & Tilt Control",
                "Week 3 Checkpoint: Protecting Your \u20B950,000"
        };
        String[] w3Bodies = {
                "With \u20B950,000 capital, risking 1-2% means losing at most \u20B9500 to \u20B91,000 per trade. Even 10 losses in a row leaves you with \u20B940,000+ to recover.",
                "With a 1:2 Risk-to-Reward ratio (risk \u20B9500 to make \u20B91,000), you only need to win 40% of your trades to be profitable! You don't need a 90% win rate.",
                "At 50x leverage, a tiny 1.8% move liquidates you. At 10x, you have ~9% room. Leverage does NOT make a bad trade good—it only shrinks your margin for error.",
                "Place your Stop-Loss where your trade idea is invalidated (e.g., just below the swing low for a Long)—never at an arbitrary random dollar amount.",
                "Once a trade hits 1:2 profit, you can close half or move your Stop-Loss to breakeven. Never let a big green winner turn into a red loser.",
                "Revenge trading—doubling leverage right after a loss to 'win it back'—is the #1 account killer. If you lose 2 trades in a row, step away from the screen.",
                "Review your Order History and click 'AI Review Last Trade' to audit your discipline, leverage, and fee efficiency."
        };
        for (int i = 0; i < 7; i++) {
            int day = 15 + i;
            addDay(day, "Week 3: Risk & Psychology", w3Titles[i], w3Bodies[i],
                    "Practice a trade on /trade/SOLUSD risking no more than \u20B91,000 with a 1:2 TP/SL.",
                    List.of(
                            new QuizQuestion("With a 1:2 Risk-to-Reward ratio, can you be profitable with a 40% win rate?",
                                    List.of("Yes, mathematically profitable", "No, you need 80%+", "Impossible"), 0,
                                    "4 wins x \u20B91,000 (\u20B94,000) minus 6 losses x \u20B9500 (\u20B93,000) = +\u20B91,000 net profit!"),
                            new QuizQuestion("What is the #1 rule after taking 2 consecutive losses?",
                                    List.of("Pause and review; never revenge trade", "Increase leverage to 100x", "Remove Stop-Loss"), 0,
                                    "Stepping away prevents emotional tilt from wiping out weeks of progress."),
                            new QuizQuestion("Where should a Long Stop-Loss be placed?",
                                    List.of("Below the structure invalidation / swing low", "Exactly $1 below entry", "No Stop-Loss"), 0,
                                    "Structure-based stops keep you in valid setups and exit quickly when wrong.")
                    ));
        }

        // WEEK 4: Indicators, Derivatives & Mastery (Days 22-30)
        String[] w4Titles = {
                "EMA 9 & EMA 21 Trend Confluence",
                "RSI (14) & Bullish/Bearish Divergence",
                "Volume Confirmation on Breakouts",
                "Reading Funding Rates & Crowded Trades",
                "Open Interest: New Money vs Short Covering",
                "Intro to Crypto Options (Calls & Puts)",
                "Trading RWA & US Stock Tokens (Gold / NVDA)",
                "Building Your Personal Trading Checklist",
                "Day 30 Graduation: 0% to 85% Trading Readiness"
        };
        String[] w4Bodies = {
                "EMAs smooth out price noise. When EMA 9 is above EMA 21 and price pulls back to touch them in an uptrend, it acts as dynamic support.",
                "RSI above 70 is overbought; below 30 is oversold. Even stronger: Bullish Divergence (price makes a Lower Low, but RSI makes a Higher Low) signals fading selling pressure.",
                "A breakout with LOW volume is often a trap. A true breakout is backed by a clear spike in trading volume showing real conviction.",
                "Very high positive funding means almost everyone is Long and paying Shorts. Crowded trades often trigger sharp 'long squeezes' downward.",
                "Rising Price + Rising Open Interest = strong new trend money entering. Rising Price + Falling OI = mostly shorts closing (weaker rally).",
                "Buying a Call option gives you upside exposure with strictly capped downside (the premium paid)—zero liquidation risk! Explore the Options tab on /markets.",
                "Gold (XAUTUSD, 0.01% fee) and US Stock tokens (NVDABUSD, 0.02% fee) let you diversify outside crypto volatility with lower fees.",
                "Every pro uses a pre-flight checklist: 1) Higher-TF Trend? 2) Key S/R Zone? 3) Risk <= 2%? 4) R:R >= 1:2? 5) SL & TP set?",
                "Congratulations! Completing all 30 days gives you 85% of the core structural, risk, and execution knowledge of a disciplined trader. The final 15% is built through consistent journaling."
        };
        for (int i = 0; i < 9; i++) {
            int day = 22 + i;
            addDay(day, "Week 4: Pro Confluence", w4Titles[i], w4Bodies[i],
                    "Test this concept live on /trade/BTCUSD or /markets and ask Nectar Buddy for feedback.",
                    List.of(
                            new QuizQuestion("What confirms a genuine breakout above resistance?",
                                    List.of("A strong spike in Volume", "Tiny volume", "High leverage"), 0,
                                    "High volume proves real buyers are committing capital to the breakout."),
                            new QuizQuestion("What is Bullish RSI Divergence?",
                                    List.of("Price makes Lower Low while RSI makes Higher Low", "Price and RSI both drop", "RSI hits 100"), 0,
                                    "It shows downward momentum is weakening even as price dips."),
                            new QuizQuestion("What makes a trading strategy repeatable over months?",
                                    List.of("Following a written checklist & risk rules every trade", "Guessing on news", "All-in 100x trades"), 0,
                                    "Consistency in risk management and execution beats lucky one-off wins.")
                    ));
        }
    }

    private void addDay(int day, String week, String title, String body, String mission, List<QuizQuestion> quiz) {
        curriculum.add(new DayLesson(day, week, title, body, mission, quiz));
    }
}