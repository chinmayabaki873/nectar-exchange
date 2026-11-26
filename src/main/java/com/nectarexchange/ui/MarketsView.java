package com.nectarexchange.ui;

import com.nectarexchange.feed.DeltaMarketFeedService;
import com.nectarexchange.feed.MarketSummary;
import com.nectarexchange.model.AppUser;
import com.nectarexchange.model.TradePosition;
import com.nectarexchange.service.PaperTradingService;
import com.nectarexchange.service.UserService;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.router.RouteAlias;
import com.vaadin.flow.spring.security.AuthenticationContext;
import jakarta.annotation.security.PermitAll;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.*;
import java.util.stream.Collectors;

@Route(value = "markets", layout = MainLayout.class)
@RouteAlias(value = "", layout = MainLayout.class)
@PageTitle("Markets | Nectar Exchange")
@PermitAll
public class MarketsView extends Div {

    private final UserService userService;
    private final AuthenticationContext authContext;
    private final DeltaMarketFeedService feedService;
    private final PaperTradingService tradingService;

    private Span walletPill;
    private final Div tableBody = new Div();
    private final Div analyticsContainer = new Div();

    private String activeSubTab = "Futures";
    private String activeCategory = "ALL";
    private String searchQuery = "";
    private String sortColumn = "volume";
    private boolean sortAsc = false;
    private final Set<String> watchlist = new HashSet<>(List.of("BTCUSD", "ETHUSD", "SOLUSD"));

    private final Map<String, Span> subTabSpans = new LinkedHashMap<>();
    private final Map<String, Span> pillSpans = new LinkedHashMap<>();

    public MarketsView(UserService userService,
                       AuthenticationContext authContext,
                       DeltaMarketFeedService feedService,
                       PaperTradingService tradingService) {
        this.userService = userService;
        this.authContext = authContext;
        this.feedService = feedService;
        this.tradingService = tradingService;

        setSizeFull();
        getStyle().set("background", "var(--bg-main)").set("min-height", "100vh");

        add(buildCarousel(), buildSubTabs(), buildPillsBar(), buildMarketsSection(), buildFooter());
        renderTable();
    }

    private Div buildNavbar() {
        Div nav = new Div();
        nav.addClassName("dx-nav");

        Div left = new Div();
        left.addClassName("dx-nav-left");

        Html logo = new Html("""
            <div style="display:flex;align-items:center;gap:8px;cursor:pointer;margin-right:8px;">
              <svg width="26" height="26" viewBox="0 0 32 32" fill="none">
                <defs>
                  <linearGradient id="nxGrad" x1="0" y1="0" x2="32" y2="32" gradientUnits="userSpaceOnUse">
                    <stop offset="0%" stop-color="#8B5CF6"/>
                    <stop offset="100%" stop-color="#06B6D4"/>
                  </linearGradient>
                </defs>
                <polygon points="16,2 28,9 28,23 16,30 4,23 4,9" fill="url(#nxGrad)" fill-opacity="0.18" stroke="url(#nxGrad)" stroke-width="2.2"/>
                <path d="M11 22V10L21 22V10" stroke="#FFFFFF" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>
              </svg>
              <div style="line-height:1.05;">
                <div style="font-size:12px;font-weight:800;color:#FFF;letter-spacing:0.2px;">Nectar</div>
                <div style="font-size:11px;font-weight:500;color:#848E9C;">Exchange</div>
              </div>
              <span style="font-size:10px;font-weight:700;color:#9BA3AF;border-left:1px solid #2A303C;padding-left:7px;letter-spacing:0.6px;">LEARN</span>
            </div>
        """);
        logo.getElement().addEventListener("click", e -> selectSubTab("Futures"));

        Span rwa = navItem("RWA Tokens", false, () -> selectSubTab("RWA Tokens"));
        Span newTag = new Span("New");
        newTag.addClassName("dx-new-tag");
        rwa.add(newTag);

        Input topSearch = new Input();
        topSearch.setPlaceholder("Search 100+ coins...");
        topSearch.addClassName("dx-search-box");
        topSearch.getElement().addEventListener("input", e -> {
            this.searchQuery = e.getEventData().path("element.value").asText("").trim().toLowerCase();
            renderTable();
        }).addEventData("element.value");

        left.add(logo,
                navItem("Markets", true, () -> selectSubTab("Futures")),
                navItem("Futures", false, () -> UI.getCurrent().navigate("trade/BTCUSD")),
                navItem("Options", false, () -> selectSubTab("Options")),
                rwa,
                navItem("Algo Marketplace", false, () -> openInfoDialog("Algo Marketplace (Learning Templates)",
                        "1. Moving Average Crossover (EMA 9/21)\n2. RSI Oversold Reversal (RSI < 30)\n3. Breakout Momentum with 1% Risk Rule\n\nOpen any contract in the Trading Terminal to practice live with your \u20B950,000 virtual margin.")),
                navItem("AlgoHub v", false, () -> openInfoDialog("AlgoHub Live Feed",
                        "Live market catalog synced directly from https://api.india.delta.exchange/v2/tickers (" + feedService.getAllMarkets().size() + " contracts loaded).")),
                navItem("More v", false, () -> openInfoDialog("Fee Schedule & Learning Rules",
                        "Ã¢â‚¬Â¢ Crypto Perpetuals: 0.05% Taker / 0.02% Maker + 18% GST\nÃ¢â‚¬Â¢ Gold & Silver Tokens (XAUT/PAXG): 0.01% + 18% GST\nÃ¢â‚¬Â¢ US Stock Tokens: 0.02% + 18% GST\nÃ¢â‚¬Â¢ Starting Capital: \u20B950,000 Virtual INR")),
                topSearch);

        Div right = new Div();
        right.addClassName("dx-nav-right");

        Button addFunds = new Button("Add Funds", e -> openVirtualFundsModal());
        addFunds.addClassName("dx-btn-orange");

        walletPill = new Span(formatBalance());
        walletPill.addClassNames("dx-wallet-pill", "mono");
        walletPill.addClickListener(e -> openVirtualFundsModal());

        Span logout = new Span("Sign Out");
        logout.getStyle().set("font-size", "12px").set("color", "#848E9C").set("cursor", "pointer");
        logout.addClickListener(e -> authContext.logout());

        right.add(addFunds, walletPill, logout);
        nav.add(left, right);
        return nav;
    }

    private Span navItem(String text, boolean active, Runnable action) {
        Span s = new Span(text);
        s.addClassName("dx-nav-item");
        if (active) s.addClassName("active");
        s.addClickListener(e -> action.run());
        return s;
    }

    private Div buildCarousel() {
        Div wrap = new Div();
        wrap.addClassName("dx-carousel");

        Div leftArrow = new Div("<");
        leftArrow.addClassName("dx-arrow");

        // Dynamic Top 4 Coins from live Delta Exchange feed
        List<MarketSummary> top4 = feedService.getAllMarkets().stream()
                .filter(m -> "Futures".equals(m.tabType()))
                .limit(4)
                .toList();

        StringBuilder topHtml = new StringBuilder("""
            <div>
              <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px;">
                <span style="font-size:13px;font-weight:700;color:#EAECEF;">Top Coins (Live)</span>
                <span style="font-size:10px;color:#00D4AA;font-weight:700;">LIVE</span>
              </div>
              <div style="display:flex;flex-direction:column;gap:6px;font-size:11.5px;">
        """);
        for (MarketSummary m : top4) {
            String clr = m.change24hPct() >= 0 ? "#00D4AA" : "#FF4D6A";
            topHtml.append(String.format(Locale.US,
                    "<div style='display:flex;justify-content:space-between;'><span><b>%s</b></span><span class='mono'>$%,.2f <span style='color:%s;'>%+.2f%%</span></span></div>",
                    m.symbol(), m.markPrice(), clr, m.change24hPct()));
        }
        topHtml.append("</div></div>");

        Div c1 = new Div();
        c1.addClassNames("dx-card", "dx-card-1");
        c1.add(new Html(topHtml.toString()));
        c1.addClickListener(e -> UI.getCurrent().navigate("trade/BTCUSD"));

        // Dynamic Top Gainer Card
        MarketSummary topGainer = feedService.getAllMarkets().stream()
                .filter(m -> "Futures".equals(m.tabType()) || "RWA Tokens".equals(m.tabType()))
                .max(Comparator.comparingDouble(MarketSummary::change24hPct))
                .orElse(null);
        String gSym = topGainer != null ? topGainer.symbol() : "BTCUSD";
        String gDesc = topGainer != null ? topGainer.description() : "Top 24h Mover";
        String gPct = topGainer != null ? String.format(Locale.US, "%+.2f%%", topGainer.change24hPct()) : "+0.00%";

        Div c2 = new Div();
        c2.addClassNames("dx-card", "dx-card-2");
        c2.add(new Html(String.format("""
            <div style="display:flex;justify-content:space-between;align-items:flex-start;">
              <div>
                <div style="font-size:15px;font-weight:700;color:#FFF;">%s</div>
                <div style="font-size:11.5px;color:#A0A8B4;margin-top:2px;">%s</div>
              </div>
              <div style="text-align:right;margin-top:24px;">
                <div style="font-size:22px;font-weight:800;color:#00D4AA;line-height:1;">%s</div>
                <div style="font-size:11px;color:#C2C9D6;margin-top:4px;">Top 24h Gainer</div>
              </div>
            </div>
        """, gSym, gDesc, gPct)));
        Button btn2 = new Button("TRADE NOW >", e -> UI.getCurrent().navigate("trade/" + gSym));
        btn2.addClassName("dx-trade-btn-white");
        c2.add(btn2);

        Div c3 = new Div();
        c3.addClassNames("dx-card", "dx-card-3");
        c3.add(new Html("""
            <div style="display:flex;justify-content:space-between;align-items:center;">
              <div>
                <div style="font-size:20px;font-weight:800;line-height:1.1;"><span style="color:#00D4AA;">Zero</span> <span style="color:#14171C;">Real Money</span></div>
                <div style="margin-top:8px;font-size:10.5px;color:#333;">
                  <span style="background:#8B5CF6;color:#FFF;padding:2px 6px;border-radius:10px;font-weight:700;">Ã¢â€šÂ¹50,000 Virtual</span> Ã‚Â <b>Free Reset</b>
                </div>
                <div style="margin-top:5px;font-size:10.5px;color:#333;">
                  <span style="background:#14171C;color:#FFF;padding:2px 6px;border-radius:10px;font-weight:700;">Ollama AI Coach</span> Ã‚Â <b>24/7 Notes</b>
                </div>
              </div>
              <div style="background:#14171C;color:#00D4AA;font-weight:800;font-size:12px;padding:8px 10px;border-radius:6px;text-align:center;">
                0 RISK<br/><span style="font-size:9px;color:#FFF;">LEARN</span>
              </div>
            </div>
        """));
        Button btn3 = new Button("TRADE NOW >", e -> UI.getCurrent().navigate("trade/BTCUSD"));
        btn3.addClassName("dx-trade-btn-orange");
        c3.add(btn3);

        Div c4 = new Div();
        c4.addClassNames("dx-card", "dx-card-4");
        c4.add(new Html("""
            <div style="display:flex;justify-content:space-between;align-items:flex-start;">
              <div>
                <div style="font-size:17px;font-weight:800;color:#FFF;line-height:1.15;">Live Delta<br/>Catalog</div>
                <div style="font-size:11.5px;color:#C2C9D6;margin-top:4px;">Real prices, <span style="color:#F0B90B;font-weight:700;">Real fees</span></div>
              </div>
              <div style="border:1px solid #6E582A;border-radius:4px;padding:6px 10px;text-align:center;background:rgba(240,185,11,0.08);">
                <div style="font-size:8px;color:#F0B90B;font-weight:700;">CONTRACTS</div>
                <div style="font-size:15px;font-weight:800;color:#FFF;">100+</div>
                <div style="font-size:8px;color:#848E9C;">LIVE</div>
              </div>
            </div>
        """));
        Button btn4 = new Button("VIEW OPTIONS >", e -> selectSubTab("Options"));
        btn4.addClassName("dx-trade-btn-white");
        c4.add(btn4);

        Div rightArrow = new Div(">");
        rightArrow.addClassName("dx-arrow");

        wrap.add(leftArrow, c1, c2, c3, c4, rightArrow);
        return wrap;
    }

    private Div buildSubTabs() {
        Div bar = new Div();
        bar.addClassName("dx-subtabs-bar");

        Div tabs = new Div();
        tabs.addClassName("dx-subtabs");
        List<String> names = List.of("Watchlist", "Futures", "Options", "RWA Tokens", "Spot", "Analytics");
        for (String name : names) {
            Span t = new Span(name);
            t.addClassName("dx-subtab");
            if (name.equals(activeSubTab)) t.addClassName("active");
            t.addClickListener(e -> selectSubTab(name));
            subTabSpans.put(name, t);
            tabs.add(t);
        }

        Div right = new Div();
        right.getStyle().set("display", "flex").set("align-items", "center").set("gap", "14px").set("padding-bottom", "8px");
        Span vol = new Span("24 hr Volume  " + formatCompactUsd(feedService.getTotal24hVolumeUsd()));
        vol.addClassName("mono");
        vol.getStyle().set("font-size", "11.5px").set("color", "#848E9C");

        Span refresh = new Span("Sync Live");
        refresh.getStyle().set("font-size", "11.5px").set("color", "#00D4AA").set("border", "1px solid #1E3A2F")
                .set("padding", "4px 10px").set("border-radius", "4px").set("cursor", "pointer");
        refresh.addClickListener(e -> {
            feedService.fetchAllTickersRest();
            renderTable();
            Notification.show("Synced " + feedService.getAllMarkets().size() + " live contracts from Delta Exchange!", 2500, Notification.Position.BOTTOM_END);
        });

        Span dl = new Span("Download CSV");
        dl.getStyle().set("font-size", "11.5px").set("color", "#EAECEF").set("border", "1px solid #2A303C")
                .set("padding", "4px 10px").set("border-radius", "4px").set("cursor", "pointer");
        dl.addClickListener(e -> downloadMarketsCsv());

        right.add(vol, refresh, dl);
        bar.add(tabs, right);
        return bar;
    }

    private void selectSubTab(String tab) {
        this.activeSubTab = tab;
        subTabSpans.forEach((k, span) -> {
            if (k.equals(tab)) span.addClassName("active");
            else span.removeClassName("active");
        });
        renderTable();
    }

    private Div buildPillsBar() {
        Div bar = new Div();
        bar.addClassName("dx-pills-bar");

        Div pills = new Div();
        pills.addClassName("dx-pills-wrap");
        List<String> cats = List.of("ALL", "COMMODITY TOKENS", "US STOCK TOKENS",
                "LAYER 1", "SMART CONTRACTS", "SOLANA ECOSYSTEM", "DEFI", "GAMING", "AI", "MEME");
        for (String cat : cats) {
            Span p = new Span(cat);
            p.addClassName("dx-pill");
            if (cat.equals(activeCategory)) p.addClassName("active");
            p.addClickListener(e -> {
                this.activeCategory = cat;
                pillSpans.forEach((k, sp) -> {
                    if (k.equals(cat)) sp.addClassName("active");
                    else sp.removeClassName("active");
                });
                if ("Analytics".equals(activeSubTab)) selectSubTab("Futures");
                else renderTable();
            });
            pillSpans.put(cat, p);
            pills.add(p);
        }

        Input tableSearch = new Input();
        tableSearch.setPlaceholder("Filter symbol...");
        tableSearch.addClassName("dx-search-box");
        tableSearch.getStyle().set("width", "190px");
        tableSearch.getElement().addEventListener("input", e -> {
            this.searchQuery = e.getEventData().path("element.value").asText("").trim().toLowerCase();
            renderTable();
        }).addEventData("element.value");

        bar.add(pills, tableSearch);
        return bar;
    }

    private Div buildMarketsSection() {
        Div wrap = new Div();
        wrap.addClassName("dx-table-wrap");

        Div header = new Div();
        header.addClassNames("dx-grid-row", "dx-grid-header");
        header.add(
                sortHeader("Contract", "symbol", false),
                new Span("Description"),
                sortHeader("Last Price", "price", true),
                sortHeader("24h Change", "change", true),
                sortHeader("24h Volume", "volume", true),
                numSpan("Open Interest", "#798290"),
                numSpan("24h Prices", "#798290"),
                numSpan("Funding", "#798290")
        );

        wrap.add(header, tableBody, analyticsContainer);
        return wrap;
    }

    private Span sortHeader(String label, String colKey, boolean rightAlign) {
        Span s = new Span(label + " \u2195");
        if (rightAlign) s.addClassName("dx-num");
        s.getStyle().set("cursor", "pointer").set("color", "#9BA3AF");
        s.addClickListener(e -> {
            if (sortColumn.equals(colKey)) sortAsc = !sortAsc;
            else { sortColumn = colKey; sortAsc = false; }
            renderTable();
        });
        return s;
    }

    private void renderTable() {
        tableBody.removeAll();
        analyticsContainer.removeAll();

        if ("Analytics".equals(activeSubTab)) {
            renderAnalyticsPanel();
            return;
        }

        List<MarketSummary> filtered = feedService.getAllMarkets().stream()
                .filter(r -> switch (activeSubTab) {
                    case "Watchlist" -> watchlist.contains(r.symbol());
                    case "Options" -> "Options".equals(r.tabType());
                    case "RWA Tokens" -> "RWA Tokens".equals(r.tabType());
                    case "Spot" -> List.of("BTCUSD", "ETHUSD", "SOLUSD", "XRPUSD", "BNBUSD", "DOGEUSD").contains(r.symbol());
                    default -> "Futures".equals(r.tabType()) || "RWA Tokens".equals(r.tabType());
                })
                .filter(r -> "ALL".equals(activeCategory) || r.categories().contains(activeCategory))
                .filter(r -> searchQuery.isEmpty()
                        || r.symbol().toLowerCase().contains(searchQuery)
                        || r.description().toLowerCase().contains(searchQuery))
                .sorted((a, b) -> {
                    int cmp = switch (sortColumn) {
                        case "symbol" -> a.symbol().compareTo(b.symbol());
                        case "price" -> Double.compare(a.markPrice(), b.markPrice());
                        case "change" -> Double.compare(a.change24hPct(), b.change24hPct());
                        default -> Double.compare(a.turnoverUsd(), b.turnoverUsd());
                    };
                    return sortAsc ? cmp : -cmp;
                })
                .limit(120)
                .collect(Collectors.toList());

        if (filtered.isEmpty()) {
            Div empty = new Div("No contracts match your current filter (" + activeSubTab + " / " + activeCategory + ").");
            empty.getStyle().set("padding", "30px").set("text-align", "center").set("color", "#848E9C").set("font-size", "13px");
            tableBody.add(empty);
            return;
        }

        for (MarketSummary r : filtered) {
            Div row = new Div();
            row.addClassNames("dx-grid-row", "dx-grid-data");
            row.addClickListener(e -> UI.getCurrent().navigate("trade/" + r.symbol()));

            Div symCol = new Div();
            symCol.getStyle().set("display", "flex").set("align-items", "center").set("gap", "8px");

            boolean starred = watchlist.contains(r.symbol());
            Span star = new Span("\u2605");
            star.getStyle().set("color", starred ? "#F0B90B" : "#4B5362").set("font-size", "14px").set("cursor", "pointer");
            star.getElement().addEventListener("click", ev -> {
                if (watchlist.contains(r.symbol())) watchlist.remove(r.symbol());
                else watchlist.add(r.symbol());
                renderTable();
            }).addEventData("event.stopPropagation()");

            Div symStack = new Div();
            if (r.feeBadge() != null) {
                Span fb = new Span(r.feeBadge());
                fb.addClassName("dx-fee-badge");
                symStack.add(fb, new Div(r.symbol()));
            } else {
                symStack.setText(r.symbol());
            }
            symStack.getStyle().set("font-weight", "600").set("color", "#EAECEF");
            symCol.add(star, symStack);

            Div descCol = new Div();
            Span dText = new Span(r.description());
            dText.getStyle().set("color", "#B7BFC9");
            Span lev = new Span(r.leverage());
            lev.addClassName("dx-lev-badge");
            descCol.add(dText, lev);

            Div hl = new Div();
            hl.addClassNames("dx-num", "mono");
            hl.getStyle().set("font-size", "11px").set("color", "#848E9C").set("line-height", "1.35");
            hl.add(new Div("High: " + formatPrice(r.high24h())), new Div("Low: " + formatPrice(r.low24h())));

            row.add(
                    symCol,
                    descCol,
                    numSpan("$" + formatPrice(r.markPrice()), "#EAECEF"),
                    numSpan(String.format(Locale.US, "%+.2f%%", r.change24hPct()), r.change24hPct() >= 0 ? "#00D4AA" : "#FF4D6A"),
                    numSpan(formatCompactUsd(r.turnoverUsd()), "#EAECEF"),
                    numSpan(formatCompactUsd(r.oiValueUsd()), "#EAECEF"),
                    hl,
                    numSpan(String.format(Locale.US, "%.4f%%", r.fundingRate()), "#00D4AA")
            );
            tableBody.add(row);
        }
    }

    private String formatPrice(double p) {
        if (p < 0.01) return String.format(Locale.US, "%.6f", p);
        if (p < 1.0) return String.format(Locale.US, "%.4f", p);
        return String.format(Locale.US, "%,.2f", p);
    }

    private String formatCompactUsd(double val) {
        if (val >= 1_000_000_000) return String.format(Locale.US, "$%.2fB", val / 1_000_000_000.0);
        if (val >= 1_000_000) return String.format(Locale.US, "$%.2fM", val / 1_000_000.0);
        if (val >= 1_000) return String.format(Locale.US, "$%.1fK", val / 1_000.0);
        return String.format(Locale.US, "$%.0f", val);
    }

    private void renderAnalyticsPanel() {
        AppUser user = userService.getCurrentUser();
        List<TradePosition> closed = user != null ? tradingService.getClosedHistory(user.getEmail()) : List.of();
        BigDecimal totalPnl = closed.stream()
                .map(p -> p.getRealizedPnlInr() != null ? p.getRealizedPnlInr() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalFees = closed.stream()
                .map(TradePosition::getTotalChargesInr)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long wins = closed.stream().filter(p -> p.getRealizedPnlInr() != null && p.getRealizedPnlInr().compareTo(BigDecimal.ZERO) > 0).count();
        double winRate = closed.isEmpty() ? 0.0 : (wins * 100.0 / closed.size());

        Div card = new Div();
        card.addClassName("delta-panel");
        card.getStyle().set("padding", "20px").set("margin-top", "12px").set("display", "grid")
                .set("grid-template-columns", "repeat(4, 1fr)").set("gap", "16px");

        card.add(
                statBox("Virtual Balance", formatBalance(), "#EAECEF"),
                statBox("Closed Trades / Win Rate", closed.size() + " trades (" + String.format("%.1f%%", winRate) + ")", "#00D4AA"),
                statBox("Net Realized PnL", "\u20B9" + totalPnl, totalPnl.compareTo(BigDecimal.ZERO) >= 0 ? "#00D4AA" : "#FF4D6A"),
                statBox("Total Fees + GST Paid", "\u20B9" + totalFees, "#8B5CF6")
        );
        analyticsContainer.add(card);
    }

    private Div statBox(String label, String val, String color) {
        Div d = new Div();
        Span l = new Span(label);
        l.getStyle().set("font-size", "11px").set("color", "#848E9C").set("display", "block");
        Span v = new Span(val);
        v.addClassName("mono");
        v.getStyle().set("font-size", "18px").set("font-weight", "800").set("color", color).set("margin-top", "4px").set("display", "block");
        d.add(l, v);
        return d;
    }

    private void downloadMarketsCsv() {
        StringBuilder csv = new StringBuilder("Symbol,Description,Leverage,LastPrice,Change24h,VolumeUSD,Funding\\n");
        for (MarketSummary r : feedService.getAllMarkets()) {
            csv.append(r.symbol()).append(",").append(r.description().replace(",", "")).append(",").append(r.leverage()).append(",")
               .append(r.markPrice()).append(",").append(r.change24hPct()).append("%,").append(r.turnoverUsd()).append(",").append(r.fundingRate()).append("\\n");
        }
        UI.getCurrent().getPage().executeJs(
                "const blob = new Blob([$0], {type: 'text/csv'});" +
                "const a = document.createElement('a'); a.href = URL.createObjectURL(blob);" +
                "a.download = 'nectar-exchange-live-markets.csv'; a.click();", csv.toString());
        Notification.show("Downloaded nectar-exchange-live-markets.csv", 2500, Notification.Position.BOTTOM_END);
    }

    private void openInfoDialog(String title, String content) {
        Dialog d = new Dialog();
        d.setHeaderTitle(title);
        Div body = new Div(content);
        body.getStyle().set("white-space", "pre-line").set("font-size", "13px").set("color", "#C2C9D6").set("max-width", "440px").set("line-height", "1.6");
        Button close = new Button("Got it", e -> d.close());
        close.addClassName("dx-btn-orange");
        d.add(body);
        d.getFooter().add(close);
        d.open();
    }

    private Span numSpan(String text, String color) {
        Span s = new Span(text);
        s.addClassNames("dx-num", "mono");
        s.getStyle().set("color", color);
        return s;
    }

    private Div buildFooter() {
        Div footer = new Div();
        footer.addClassName("dx-footer");
        Span left = new Span("\u25CF Connected (" + feedService.getAllMarkets().size() + " Live Delta Contracts)");
        left.getStyle().set("color", "#00D4AA");
        Span right = new Span("AI Coach & Notes");
        right.getStyle().set("color", "#8B5CF6").set("font-weight", "600").set("cursor", "pointer");
        right.addClickListener(e -> UI.getCurrent().navigate("trade/BTCUSD"));
        footer.add(left, right);
        return footer;
    }

    private void openVirtualFundsModal() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Virtual Paper-Trading Margin");

        VerticalLayout body = new VerticalLayout();
        body.setWidth("360px");
        body.add(new Span("Nectar Exchange uses 100% virtual capital for risk-free learning. Reset your balance back to \u20B950,000.00 anytime."));

        Button resetBtn = new Button("Reset Balance to \u20B950,000.00", e -> {
            AppUser user = userService.getCurrentUser();
            if (user != null) {
                userService.resetVirtualBalance(user);
                walletPill.setText(formatBalance());
                Notification.show("Virtual margin reset to \u20B950,000.00!", 3000, Notification.Position.TOP_CENTER);
            }
            dialog.close();
        });
        resetBtn.addClassName("dx-btn-orange");
        resetBtn.setWidthFull();

        body.add(resetBtn);
        dialog.add(body);
        dialog.open();
    }

    private String formatBalance() {
        AppUser user = userService.getCurrentUser();
        double bal = user != null ? user.getVirtualBalanceInr().doubleValue() : 50000.00;
        NumberFormat nf = NumberFormat.getCurrencyInstance(Locale.of("en", "IN"));
        return nf.format(bal);
    }
}