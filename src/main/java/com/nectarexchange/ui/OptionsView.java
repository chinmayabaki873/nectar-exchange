package com.nectarexchange.ui;

import com.nectarexchange.feed.DeltaMarketFeedService;
import com.nectarexchange.feed.MarketTick;
import com.nectarexchange.model.AppUser;
import com.nectarexchange.model.TradePosition;
import com.nectarexchange.service.PaperTradingService;
import com.nectarexchange.service.UserService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.PermitAll;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Route(value = "options", layout = MainLayout.class)
@PageTitle("Options Chain | Nectar Exchange")
@PermitAll
public class OptionsView extends Div {

    private final DeltaMarketFeedService feedService;
    private final UserService userService;
    private final PaperTradingService tradingService;

    private String underlying = "BTC";
    private String activeExpiry = "24 Nov 26";
    private String selectedContract = "C-BTC-60000-241126";
    private double selectedPremium = 241.0;
    private boolean isBuy = false; // Matches Delta's red Sell default in screenshot
    private boolean isLimit = false;
    private int selectedLeverage = 200;

    private final Map<String, Span> assetPills = new LinkedHashMap<>();
    private final Map<String, Span> expiryPills = new LinkedHashMap<>();

    private final Span spotBanner = new Span();
    private final Div chainBody = new Div();
    private final Div positionsList = new Div();
    private final Span posTabLabel = new Span("Positions (0)");

    // Right panel dynamic elements
    private final Span selContractTitle = new Span("\u2606 C-BTC-60000-241126");
    private final Span selPriceMetric = new Span("$241.0");
    private final Span selIndexMetric = new Span("--");
    private final Span obMidPrice = new Span("$241.0");
    private final Span obMarkPrice = new Span("M 241.0");
    private final Div obAsks = new Div();
    private final Div obBids = new Div();
    private final Div recentTrades = new Div();

    private Button buyBtn;
    private Button sellBtn;
    private Button submitBtn;
    private Span levValueSpan;
    private Input marginInput;
    private Span fundsReqSpan = new Span("\u20B92,500.00");
    private Span availMarginSpan = new Span();

    public OptionsView(DeltaMarketFeedService feedService,
                       UserService userService,
                       PaperTradingService tradingService) {
        this.feedService = feedService;
        this.userService = userService;
        this.tradingService = tradingService;

        addClassName("dx-opt-wrap");
        add(buildMainGrid(), buildBottomStatusBar());

        refreshWallet();
        renderChain();
        renderOrderBookAndTrades();
        refreshPositions();
    }

    private Div buildMainGrid() {
        Div grid = new Div();
        grid.addClassName("dx-opt-main");

        // LEFT COLUMN: Option Chain + Bottom Positions
        Div leftCol = new Div();
        leftCol.addClassName("dx-opt-left");

        Div chainPanel = new Div();
        chainPanel.addClassName("dx-opt-chain-panel");
        chainPanel.add(buildToolbar(), buildExpiryBar(), buildCallsPutsBanner(), buildChainHeader(), buildChainScrollArea());

        Div posPanel = buildPositionsPanel();
        leftCol.add(chainPanel, posPanel);

        // RIGHT COLUMN: Selected Contract Header + Order Book | Order Entry
        Div rightCol = buildRightPanel();

        grid.add(leftCol, rightCol);
        return grid;
    }

    private Div buildToolbar() {
        Div bar = new Div();
        bar.addClassName("dx-opt-toolbar");

        Div left = new Div();
        left.getStyle().set("display", "flex").set("align-items", "center").set("gap", "14px");

        Span ocTab = new Span("Option Chain");
        ocTab.getStyle().set("color", "#8B5CF6").set("font-weight", "700").set("cursor", "pointer");

        Span chartTab = new Span("Chart");
        chartTab.getStyle().set("color", "#848E9C").set("cursor", "pointer");
        chartTab.addClickListener(e -> UI.getCurrent().navigate("trade/" + underlying + "USD"));

        Div assets = new Div();
        assets.getStyle().set("display", "flex").set("gap", "6px").set("margin-left", "10px");
        for (String a : List.of("BTC", "ETH", "XAUT")) {
            Span pill = new Span(a);
            pill.addClassName("dx-exp-pill");
            if (a.equals(underlying)) pill.addClassName("active");
            pill.addClickListener(e -> {
                underlying = a;
                assetPills.forEach((k, s) -> {
                    if (k.equals(a)) s.addClassName("active");
                    else s.removeClassName("active");
                });
                renderChain();
            });
            assetPills.put(a, pill);
            assets.add(pill);
        }

        left.add(ocTab, chartTab, assets);

        Button stratBtn = new Button("Strategy Builder", e ->
                Notification.show("Strategy Builder: Combine Calls & Puts (Straddle/Strangle) in Paper Mode!", 3000, Notification.Position.TOP_CENTER));
        stratBtn.getStyle().set("background", "rgba(229,122,53,0.12)").set("color", "#8B5CF6")
                .set("border", "1px solid rgba(229,122,53,0.4)").set("padding", "4px 10px")
                .set("font-size", "11px").set("font-weight", "700").set("border-radius", "3px").set("cursor", "pointer");

        bar.add(left, stratBtn);
        return bar;
    }

    private Div buildExpiryBar() {
        Div bar = new Div();
        bar.addClassName("dx-opt-expiry-bar");

        List<String> dates = List.of("24 Nov 26", "25 Nov 26", "26 Nov 26", "27 Nov 26", "04 Dec 26", "11 Dec 26", "25 Dec 26", "29 Jan 27");
        for (String d : dates) {
            Span p = new Span(d);
            p.addClassName("dx-exp-pill");
            if (d.equals(activeExpiry)) p.addClassName("active");
            p.addClickListener(e -> {
                activeExpiry = d;
                expiryPills.forEach((k, s) -> {
                    if (k.equals(d)) s.addClassName("active");
                    else s.removeClassName("active");
                });
                renderChain();
            });
            expiryPills.put(d, p);
            bar.add(p);
        }
        return bar;
    }

    private Div buildCallsPutsBanner() {
        Div bar = new Div();
        bar.getStyle().set("display", "flex").set("justify-content", "space-between").set("align-items", "center")
                .set("padding", "6px 14px").set("background", "#111317").set("border-bottom", "1px solid #1F242D").set("font-size", "11.5px");

        Span calls = new Span("Calls");
        calls.getStyle().set("color", "#848E9C").set("font-weight", "600");

        spotBanner.addClassName("mono");
        spotBanner.getStyle().set("color", "#EAECEF").set("font-weight", "700");

        Span puts = new Span("Puts");
        puts.getStyle().set("color", "#848E9C").set("font-weight", "600");

        bar.add(calls, spotBanner, puts);
        return bar;
    }

    private Div buildChainHeader() {
        Div hdr = new Div();
        hdr.addClassNames("dx-opt-grid", "dx-opt-grid-hdr");
        hdr.add(
                new Span("Bid Qty"), new Span("Bid (P/IV)"), new Span("Mark (P/IV)"), new Span("Ask (P/IV)"), new Span("Ask Qty"), new Span("OI"),
                new Span("Strike \u2195"),
                new Span("OI"), new Span("Bid Qty"), new Span("Bid (P/IV)"), new Span("Mark (P/IV)"), new Span("Ask (P/IV)"), new Span("Ask Qty")
        );
        return hdr;
    }

    private Div buildChainScrollArea() {
        chainBody.getStyle().set("overflow-y", "auto").set("overflow-x", "auto").set("flex", "1");
        return chainBody;
    }

    private void renderChain() {
        chainBody.removeAll();
        double spot = feedService.getLatest(underlying + "USD").markPrice();
        selIndexMetric.setText(String.format(Locale.US, "%,.1f", spot));
        spotBanner.setText(String.format(Locale.US, "%s $%,.1f   |   Time to Expiry %s", underlying, spot, getExpiryCountdown()));

        List<DeltaMarketFeedService.OptionChainRow> rows = feedService.fetchLiveOptionsChain(underlying);
        if (rows.isEmpty()) {
            // Fallback generated strikes around live spot if an asset has no active weekly options
            double step = underlying.equals("BTC") ? 200.0 : (underlying.equals("ETH") ? 25.0 : 10.0);
            double atm = Math.round(spot / step) * step;
            for (int i = -6; i <= 6; i++) {
                double st = atm + i * step;
                double cm = Math.max(2.0, Math.max(0, spot - st) + step * (1.1 - Math.abs(i) * 0.1));
                double pm = Math.max(2.0, Math.max(0, st - spot) + step * (1.1 - Math.abs(i) * 0.1));
                rows.add(new DeltaMarketFeedService.OptionChainRow(
                        st, "C-" + underlying + "-" + (int) st, cm * 0.98, cm, cm * 1.02, 4_500_000,
                        "P-" + underlying + "-" + (int) st, pm * 0.98, pm, pm * 1.02, 3_800_000
                ));
            }
        }

        double closestDiff = rows.stream().mapToDouble(r -> Math.abs(r.strike() - spot)).min().orElse(0);

        for (DeltaMarketFeedService.OptionChainRow r : rows) {
            boolean isAtm = Math.abs(Math.abs(r.strike() - spot) - closestDiff) < 0.01;
            Div row = new Div();
            row.addClassNames("dx-opt-grid", "dx-opt-row", "mono");
            if (isAtm) row.addClassName("dx-opt-atm");

            String cIv = String.format(Locale.US, "%.1f%%", 48.0 + (Math.abs(r.strike() - spot) / Math.max(1, spot)) * 120.0);
            String pIv = String.format(Locale.US, "%.1f%%", 51.0 + (Math.abs(r.strike() - spot) / Math.max(1, spot)) * 125.0);

            Span strikeCell = new Span((isAtm ? "\u2605 " : "") + String.format(Locale.US, "%.0f", r.strike()) + (isAtm ? " \u2605" : ""));
            strikeCell.getStyle().set("font-weight", "800").set("color", isAtm ? "#8B5CF6" : "#EAECEF")
                    .set("background", "#1A1E26").set("padding", "4px 4px").set("border-radius", "3px");

            row.add(
                    qtyCell("12.50"),
                    priceIvCell(r.callBid(), cIv, "#00D4AA", () -> selectOption(r.callSym(), r.callMark())),
                    priceIvCell(r.callMark(), cIv, "#EAECEF", () -> selectOption(r.callSym(), r.callMark())),
                    priceIvCell(r.callAsk(), cIv, "#FF4D6A", () -> selectOption(r.callSym(), r.callMark())),
                    qtyCell("8.33"),
                    oiCell(r.callOi(), "#00D4AA"),
                    strikeCell,
                    oiCell(r.putOi(), "#FF4D6A"),
                    qtyCell("1.98"),
                    priceIvCell(r.putBid(), pIv, "#00D4AA", () -> selectOption(r.putSym(), r.putMark())),
                    priceIvCell(r.putMark(), pIv, "#EAECEF", () -> selectOption(r.putSym(), r.putMark())),
                    priceIvCell(r.putAsk(), pIv, "#FF4D6A", () -> selectOption(r.putSym(), r.putMark())),
                    qtyCell("9.48")
            );
            chainBody.add(row);
        }
    }

    private Div priceIvCell(double price, String iv, String color, Runnable onClick) {
        Div d = new Div();
        d.getStyle().set("cursor", "pointer").set("line-height", "1.2");
        Span p = new Span(String.format(Locale.US, "$%.1f", price));
        p.getStyle().set("color", color).set("font-weight", "600").set("display", "block");
        Span i = new Span(iv);
        i.getStyle().set("color", "#636B78").set("font-size", "9.5px").set("display", "block");
        d.add(p, i);
        d.addClickListener(e -> onClick.run());
        return d;
    }

    private Span qtyCell(String q) {
        Span s = new Span(q);
        s.getStyle().set("color", "#9BA3AF").set("font-size", "10.5px");
        return s;
    }

    private Span oiCell(double oi, String barColor) {
        String txt = oi >= 1_000_000 ? String.format(Locale.US, "$%.2fM", oi / 1_000_000.0)
                : (oi >= 1_000 ? String.format(Locale.US, "$%.1fK", oi / 1_000.0) : "$540K");
        Span s = new Span(txt);
        s.getStyle().set("color", "#C2C9D6").set("font-size", "10.5px")
                .set("border-bottom", "2px solid " + barColor).set("padding-bottom", "1px");
        return s;
    }

    private Div buildRightPanel() {
        Div panel = new Div();
        panel.addClassName("dx-opt-right");

        // Top Contract Header
        Div hdr = new Div();
        hdr.getStyle().set("display", "flex").set("justify-content", "space-between").set("align-items", "center")
                .set("padding", "8px 12px").set("border-bottom", "1px solid #1F242D").set("font-size", "11.5px");
        selContractTitle.getStyle().set("font-weight", "800").set("color", "#FFFFFF");
        Span meta = new Span("Delta 0.68  |  Lot 0.001 " + underlying);
        meta.getStyle().set("color", "#848E9C").set("font-size", "10.5px");
        hdr.add(selContractTitle, meta);

        // Mini Metrics Row
        Div metrics = new Div();
        metrics.getStyle().set("display", "grid").set("grid-template-columns", "repeat(5, 1fr)")
                .set("padding", "6px 12px").set("border-bottom", "1px solid #1F242D").set("background", "#111317");
        metrics.add(
                miniMetric("24h Chg", "-14.2%", "#FF4D6A"),
                miniMetricDynamic("Price", selPriceMetric, "#8B5CF6"),
                miniMetricDynamic("Index", selIndexMetric, "#EAECEF"),
                miniMetric("Mark IV", "53.3%", "#EAECEF"),
                miniMetric("24h Vol", "$5.13M", "#EAECEF")
        );

        // Split: Order Book (Left) + Order Entry (Right)
        Div split = new Div();
        split.addClassName("dx-opt-right-split");

        // Order Book + Recent Trades
        Div obCol = new Div();
        obCol.getStyle().set("border-right", "1px solid #1F242D").set("padding", "8px").set("display", "flex").set("flex-direction", "column").set("overflow", "hidden");

        Span obTitle = new Span("Order Book");
        obTitle.getStyle().set("font-size", "11.5px").set("font-weight", "700").set("color", "#EAECEF").set("margin-bottom", "4px");

        Div obHdr = new Div();
        obHdr.addClassName("dx-ob-grid");
        obHdr.getStyle().set("color", "#798290").set("font-size", "10px").set("border-bottom", "1px solid #1F242D");
        obHdr.add(new Span("Price"), new Span("Size"), new Span("Total"));

        Div midBar = new Div();
        midBar.getStyle().set("display", "flex").set("justify-content", "space-between").set("padding", "5px 2px")
                .set("border-top", "1px solid #1F242D").set("border-bottom", "1px solid #1F242D").set("margin", "3px 0");
        obMidPrice.addClassName("mono");
        obMidPrice.getStyle().set("font-size", "14px").set("font-weight", "800").set("color", "#8B5CF6");
        obMarkPrice.addClassName("mono");
        obMarkPrice.getStyle().set("font-size", "10.5px").set("color", "#848E9C");
        midBar.add(obMidPrice, obMarkPrice);

        Span rtTitle = new Span("Recent Trades");
        rtTitle.getStyle().set("font-size", "11px").set("font-weight", "700").set("color", "#EAECEF").set("margin", "6px 0 3px 0");

        obCol.add(obTitle, obHdr, obAsks, midBar, obBids, rtTitle, recentTrades);

        // Order Entry
        Div oeCol = new Div();
        oeCol.getStyle().set("padding", "10px").set("display", "flex").set("flex-direction", "column").set("gap", "8px").set("overflow-y", "auto");

        Div sideTabs = new Div();
        sideTabs.addClassName("dx-side-tabs");
        buyBtn = new Button("Buy", e -> setSide(true));
        buyBtn.addClassNames("dx-buy-tab", "inactive");
        sellBtn = new Button("Sell", e -> setSide(false));
        sellBtn.addClassNames("dx-sell-tab", "active");
        sideTabs.add(buyBtn, sellBtn);

        Div levBar = new Div();
        levBar.getStyle().set("display", "flex").set("justify-content", "space-between").set("background", "#1A1E26")
                .set("border", "1px solid #2A303C").set("border-radius", "3px").set("padding", "5px 8px").set("font-size", "11px");
        levValueSpan = new Span("200x");
        levValueSpan.getStyle().set("color", "#8B5CF6").set("font-weight", "800");
        levBar.add(new Span("Leverage"), levValueSpan);

        Div typeTabs = new Div();
        typeTabs.getStyle().set("display", "flex").set("gap", "12px").set("font-size", "11px").set("color", "#848E9C");
        Span tLim = new Span("Limit"); tLim.getStyle().set("cursor", "pointer");
        Span tMkt = new Span("Market"); tMkt.getStyle().set("color", "#FFF").set("font-weight", "700").set("border-bottom", "2px solid #8B5CF6").set("padding-bottom", "2px");
        Span tStp = new Span("Stop Limit");
        typeTabs.add(tLim, tMkt, tStp);

        marginInput = new Input();
        marginInput.setPlaceholder("Margin / Qty in \u20B9");
        marginInput.setValue("2500");
        marginInput.addClassName("dx-input-dark");
        marginInput.getElement().addEventListener("input", e -> fundsReqSpan.setText("\u20B9" + marginInput.getValue()));

        Div pctRow = new Div();
        pctRow.getStyle().set("display", "grid").set("grid-template-columns", "repeat(5, 1fr)").set("gap", "3px");
        for (int pct : List.of(10, 25, 50, 75, 100)) {
            Button b = new Button(pct + "%", e -> {
                AppUser u = userService.getCurrentUser();
                if (u != null) {
                    BigDecimal amt = u.getVirtualBalanceInr().multiply(BigDecimal.valueOf(pct)).divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN);
                    marginInput.setValue(amt.toPlainString());
                    fundsReqSpan.setText("\u20B9" + amt.toPlainString());
                }
            });
            b.getStyle().set("background", "#1A1E26").set("color", "#848E9C").set("border", "1px solid #252A34")
                    .set("font-size", "9.5px").set("padding", "3px 0").set("cursor", "pointer").set("border-radius", "2px");
            pctRow.add(b);
        }

        Div fRow = new Div();
        fRow.getStyle().set("display", "flex").set("justify-content", "space-between").set("font-size", "11px").set("color", "#848E9C");
        fRow.add(new Span("Funds req."), fundsReqSpan);

        Div aRow = new Div();
        aRow.getStyle().set("display", "flex").set("justify-content", "space-between").set("font-size", "11px").set("color", "#848E9C");
        aRow.add(new Span("Available Margin"), availMarginSpan);

        submitBtn = new Button("Sell", e -> placeOptionOrder());
        submitBtn.addClassName("dx-buy-tab");
        submitBtn.getStyle().set("background", "#FF4D6A").set("color", "#FFFFFF");
        submitBtn.setWidthFull();

        Checkbox reduceOnly = new Checkbox("Reduce Only");
        reduceOnly.getStyle().set("font-size", "11px");

        Span feesInfo = new Span("% Fees (0.03% Option Fee + 18% GST)");
        feesInfo.getStyle().set("font-size", "10.5px").set("color", "#848E9C");

        oeCol.add(sideTabs, levBar, typeTabs, marginInput, pctRow, fRow, aRow, submitBtn, reduceOnly, feesInfo);

        split.add(obCol, oeCol);
        panel.add(hdr, metrics, split);
        return panel;
    }

    private void renderOrderBookAndTrades() {
        obAsks.removeAll();
        obBids.removeAll();
        recentTrades.removeAll();

        double p = selectedPremium;
        double step = Math.max(0.5, p * 0.015);
        for (int i = 5; i >= 1; i--) {
            obAsks.add(miniObRow(p + i * step, 1.5 + i * 2.1, i * 14.2, true));
        }
        for (int i = 1; i <= 5; i++) {
            obBids.add(miniObRow(Math.max(0.5, p - i * step), 2.2 + i * 1.9, i * 12.6, false));
        }
        for (int i = 0; i < 4; i++) {
            Div r = new Div();
            r.addClassNames("dx-ob-grid", "mono");
            r.getStyle().set("font-size", "10px");
            Span pr = new Span(String.format(Locale.US, "%.1f", p + (i % 2 == 0 ? 0.5 : -0.5)));
            pr.getStyle().set("color", i % 2 == 0 ? "#00D4AA" : "#FF4D6A");
            Span sz = new Span(String.format(Locale.US, "%.3f", 0.05 + i * 0.12));
            sz.getStyle().set("color", "#EAECEF");
            Span tm = new Span("16:19:3" + (5 - i));
            tm.getStyle().set("color", "#636B78");
            r.add(pr, sz, tm);
            recentTrades.add(r);
        }
    }

    private Div miniObRow(double price, double size, double total, boolean ask) {
        Div r = new Div();
        r.addClassNames("dx-ob-grid", "mono");
        r.getStyle().set("font-size", "10.5px");
        Span p = new Span(String.format(Locale.US, "%.1f", price));
        p.getStyle().set("color", ask ? "#FF4D6A" : "#00D4AA");
        Span s = new Span(String.format(Locale.US, "%.2f", size));
        s.getStyle().set("color", "#EAECEF");
        Span t = new Span(String.format(Locale.US, "%.1f", total));
        t.getStyle().set("color", "#848E9C");
        r.add(p, s, t);
        return r;
    }

    private Div buildPositionsPanel() {
        Div box = new Div();
        box.addClassName("dx-positions-box");

        Div tabs = new Div();
        tabs.getStyle().set("display", "flex").set("gap", "18px").set("padding", "8px 14px")
                .set("border-bottom", "1px solid #1F242D").set("font-size", "11.5px");
        posTabLabel.getStyle().set("color", "#FFFFFF").set("font-weight", "700").set("border-bottom", "2px solid #8B5CF6").set("padding-bottom", "4px");
        tabs.add(posTabLabel, mutedTab("Open Orders"), mutedTab("Stop Orders"), mutedTab("Fills"), mutedTab("Order History"));

        positionsList.getStyle().set("overflow-y", "auto").set("flex", "1").set("padding", "8px 14px");
        box.add(tabs, positionsList);
        return box;
    }

    private void refreshPositions() {
        positionsList.removeAll();
        AppUser u = userService.getCurrentUser();
        if (u == null) return;
        List<TradePosition> open = tradingService.getOpenPositions(u.getEmail());
        posTabLabel.setText("Positions (" + open.size() + ")");
        if (open.isEmpty()) {
            Div empty = new Div("No open option or futures positions. Click any Call/Put price in the chain above to trade.");
            empty.getStyle().set("padding", "14px").set("font-size", "12px").set("color", "#636B78").set("text-align", "center");
            positionsList.add(empty);
            return;
        }
        for (TradePosition p : open) {
            Div row = new Div();
            row.getStyle().set("display", "grid").set("grid-template-columns", "22% 12% 16% 18% 18% 14%")
                    .set("padding", "6px 0").set("border-bottom", "1px solid #1A1E26").set("font-size", "12px").set("align-items", "center");
            Button closeBtn = new Button("Close", e -> {
                tradingService.closePosition(p.getId(), selectedPremium, "CLOSED");
                refreshWallet();
                refreshPositions();
                Notification.show("Closed " + p.getSymbol(), 2500, Notification.Position.TOP_CENTER);
            });
            closeBtn.getStyle().set("background", "#2A303C").set("color", "#EAECEF").set("border", "none")
                    .set("padding", "3px 10px").set("font-size", "11px").set("border-radius", "3px").set("cursor", "pointer");
            row.add(
                    new Span(p.getSymbol()),
                    new Span(p.getSide()),
                    new Span("\u20B9" + p.getMarginInr()),
                    new Span("Entry: $" + p.getEntryPriceUsd().setScale(2, RoundingMode.HALF_UP)),
                    new Span("Lev: " + p.getLeverage() + "x"),
                    closeBtn
            );
            positionsList.add(row);
        }
    }

    private void selectOption(String sym, double prem) {
        this.selectedContract = sym;
        this.selectedPremium = Math.max(1.0, prem);
        selContractTitle.setText("\u2606 " + sym);
        String pStr = String.format(Locale.US, "$%.1f", selectedPremium);
        selPriceMetric.setText(pStr);
        obMidPrice.setText(pStr);
        obMarkPrice.setText("M " + String.format(Locale.US, "%.1f", selectedPremium));
        renderOrderBookAndTrades();
    }

    private void setSide(boolean buy) {
        this.isBuy = buy;
        if (buy) {
            buyBtn.removeClassName("inactive");
            sellBtn.removeClassName("active");
            submitBtn.setText("Buy");
            submitBtn.getStyle().set("background", "#00D4AA").set("color", "#0B0E11");
        } else {
            buyBtn.addClassName("inactive");
            sellBtn.addClassName("active");
            submitBtn.setText("Sell");
            submitBtn.getStyle().set("background", "#FF4D6A").set("color", "#FFFFFF");
        }
    }

    private void placeOptionOrder() {
        AppUser u = userService.getCurrentUser();
        if (u == null) return;
        try {
            BigDecimal margin = new BigDecimal(marginInput.getValue().trim());
            tradingService.openMarketOrder(u, selectedContract, isBuy ? "LONG" : "SHORT", selectedPremium, margin, 10, null, null);
            Notification.show("Executed " + (isBuy ? "BUY " : "SELL ") + selectedContract + " (\u20B9" + margin + ")", 3500, Notification.Position.TOP_CENTER);
            refreshWallet();
            refreshPositions();
        } catch (Exception ex) {
            Notification.show(ex.getMessage(), 3500, Notification.Position.TOP_CENTER);
        }
    }

    private Div miniMetric(String label, String val, String color) {
        Span v = new Span(val);
        return miniMetricDynamic(label, v, color);
    }

    private Div miniMetricDynamic(String label, Span valSpan, String color) {
        Div d = new Div();
        d.getStyle().set("line-height", "1.2");
        Span l = new Span(label);
        l.getStyle().set("font-size", "9.5px").set("color", "#798290").set("display", "block");
        valSpan.addClassName("mono");
        valSpan.getStyle().set("font-size", "11px").set("font-weight", "700").set("color", color).set("display", "block");
        d.add(l, valSpan);
        return d;
    }

    private Span mutedTab(String text) {
        Span s = new Span(text);
        s.getStyle().set("color", "#848E9C").set("cursor", "pointer");
        return s;
    }

    private Div buildBottomStatusBar() {
        Div footer = new Div();
        footer.addClassName("dx-footer");
        Span left = new Span("\u25CF Connected (Delta Live Options Chain)");
        left.getStyle().set("color", "#00D4AA");
        Span right = new Span("Shortcuts  Ctrl + K   |   Live Chat");
        right.getStyle().set("color", "#8B5CF6").set("font-weight", "600").set("cursor", "pointer");
        right.addClickListener(e -> UI.getCurrent().navigate("academy"));
        footer.add(left, right);
        return footer;
    }

    private String getExpiryCountdown() {
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        ZonedDateTime expiry = now.withHour(12).withMinute(0).withSecond(0);
        if (now.isAfter(expiry)) expiry = expiry.plusDays(1);
        Duration d = Duration.between(now, expiry);
        return String.format("0d:%02dh:%02dm", d.toHours(), d.toMinutesPart());
    }

    private void refreshWallet() {
        AppUser u = userService.getCurrentUser();
        double bal = u != null ? u.getVirtualBalanceInr().doubleValue() : 50000.0;
        availMarginSpan.setText(NumberFormat.getCurrencyInstance(Locale.of("en", "IN")).format(bal));
    }
}