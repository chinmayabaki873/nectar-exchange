package com.nectarexchange.ui;

import com.nectarexchange.coach.OllamaCoachService;
import com.nectarexchange.feed.DeltaMarketFeedService;
import com.nectarexchange.feed.MarketSummary;
import com.nectarexchange.feed.MarketTick;
import com.nectarexchange.model.AppUser;
import com.nectarexchange.model.TradePosition;
import com.nectarexchange.service.PaperTradingService;
import com.nectarexchange.service.UserService;
import com.vaadin.flow.component.AttachEvent;
import com.vaadin.flow.component.DetachEvent;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.IFrame;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.router.*;
import jakarta.annotation.security.PermitAll;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Route(value = "trade", layout = MainLayout.class)
@PageTitle("Trading Terminal | Nectar Exchange")
@PermitAll
public class TerminalView extends Div implements HasUrlParameter<String> {

    private final DeltaMarketFeedService feedService;
    private final UserService userService;
    private final PaperTradingService tradingService;
    private final OllamaCoachService coachService;

    private String currentSymbol = "BTCUSD";
    private double latestPrice = 60090.0;
    private Runnable unsubscribe;

    private final ComboBox<String> symbolPicker = new ComboBox<>();
    private final Span markPriceSpan = new Span("--");
    private final Span changeSpan = new Span("--");
    private final Span indexSpan = new Span("--");
    private final Span highSpan = new Span("--");
    private final Span lowSpan = new Span("--");
    private final Span volSpan = new Span("--");
    private final Span oiSpan = new Span("--");
    private final Span fundingSpan = new Span("--");
    private final Span obMidPrice = new Span("--");
    private final Span obMarkBadge = new Span("M --");

    private final Span fundsReqSpan = new Span("\u20B90.00");
    private final Span availMarginSpan = new Span();
    private final Span feePreviewSpan = new Span();

    private final Div asksContainer = new Div();
    private final Div bidsContainer = new Div();
    private final Div recentTradesContainer = new Div();
    private final Div chartContainer = new Div();
    private final Div positionsList = new Div();

    private final Span posTabLabel = new Span("Positions (0)");
    private final Span openOrdTab = new Span("Open Orders (0)");
    private final Span stopOrdTab = new Span("Stop Orders (0)");
    private final Span fillsTab = new Span("Fills");
    private final Span histTabLabel = new Span("Order History");

    private boolean isBuySide = true;
    private boolean isLimitOrder = false;
    private String activeBottomTab = "POSITIONS";
    private int selectedLeverage = 20;

    private Button buyTabBtn;
    private Button sellTabBtn;
    private Button submitOrderBtn;
    private Span levBadgeSpan;
    private Span limitTabSpan;
    private Span marketTabSpan;
    private Div limitPriceRow;
    private Input limitPriceInput;
    private Input marginInput;
    private Div bracketWrap;
    private Input slInput;
    private Input tpInput;

    public TerminalView(DeltaMarketFeedService feedService,
                        UserService userService,
                        PaperTradingService tradingService,
                        OllamaCoachService coachService) {
        this.feedService = feedService;
        this.userService = userService;
        this.tradingService = tradingService;
        this.coachService = coachService;

        addClassName("dx-term-wrap");
        getStyle().set("height", "calc(100vh - 50px)");
        add(buildTickerBar(), buildWorkspace(), buildBottomStatusBar());
        refreshWalletDisplay();
        updateFeePreview();
    }

    @Override
    public void setParameter(BeforeEvent event, @OptionalParameter String parameter) {
        if (parameter != null && !parameter.isBlank()) {
            this.currentSymbol = parameter.toUpperCase();
        }
        symbolPicker.setValue(currentSymbol);
        setSide(isBuySide);
        feedService.subscribeSymbol(currentSymbol);
        loadTradingViewChart(currentSymbol);
        updateUI(feedService.fetchRealOrderBook(currentSymbol));
        refreshRecentTrades();
        updateFeePreview();
        refreshPositionsTable();
    }

    @Override
    protected void onAttach(AttachEvent attachEvent) {
        UI ui = attachEvent.getUI();
        unsubscribe = feedService.subscribe(tick -> {
            if (tick.symbol().equalsIgnoreCase(currentSymbol)) {
                ui.access(() -> {
                    updateUI(tick);
                    AppUser u = userService.getCurrentUser();
                    if (u != null) {
                        List<String> triggered = tradingService.checkAutoTriggers(u.getEmail(), currentSymbol, tick.markPrice());
                        for (String msg : triggered) {
                            Notification.show(msg, 5000, Notification.Position.TOP_CENTER);
                            refreshWalletDisplay();
                        }
                    }
                    if ("POSITIONS".equals(activeBottomTab)) {
                        refreshPositionsTable();
                    }
                });
            }
        });
    }

    @Override
    protected void onDetach(DetachEvent detachEvent) {
        if (unsubscribe != null) unsubscribe.run();
    }

    private Div buildTickerBar() {
        Div bar = new Div();
        bar.addClassName("dx-ticker-bar");

        List<String> syms = feedService.getAllMarkets().stream()
                .map(MarketSummary::symbol).distinct().limit(120).toList();
        symbolPicker.setItems(syms.isEmpty() ? List.of("BTCUSD", "ETHUSD", "SOLUSD", "PAXGUSD", "XAUTUSD") : syms);
        symbolPicker.setValue(currentSymbol);
        symbolPicker.setWidth("135px");
        symbolPicker.getStyle().set("--lumo-contrast-10pct", "#1A1E26").set("font-weight", "800");
        symbolPicker.addValueChangeListener(e -> {
            if (e.isFromClient() && e.getValue() != null && !e.getValue().equals(currentSymbol)) {
                UI.getCurrent().navigate("trade/" + e.getValue());
            }
        });

        markPriceSpan.addClassName("mono");
        markPriceSpan.getStyle().set("font-size", "16px").set("font-weight", "800").set("color", "#00D4AA");

        Div rightTools = new Div();
        rightTools.getStyle().set("margin-left", "auto").set("display", "flex").set("gap", "10px").set("align-items", "center");

        Span detailsBtn = new Span("Contract Details v");
        detailsBtn.getStyle().set("font-size", "11.5px").set("color", "#9BA3AF").set("cursor", "pointer");
        detailsBtn.addClickListener(e -> openContractDetailsDialog());

        Button notes = new Button("Notes", e -> openCoachingNotesDialog());
        notes.getStyle().set("background", "#1A1E26").set("color", "#00D4AA").set("border", "1px solid #1E3A2F")
                .set("padding", "3px 9px").set("font-size", "11px").set("font-weight", "700").set("border-radius", "3px").set("cursor", "pointer");

        Button ai = new Button("Nectar Buddy AI", e -> openAiCoachDialog());
        ai.addClassName("dx-btn-orange");
        ai.getStyle().set("padding", "3px 9px").set("font-size", "11px");

        rightTools.add(detailsBtn, notes, ai);

        bar.add(symbolPicker, markPriceSpan,
                metricBox("24h Change", changeSpan),
                metricBox("Index Price", indexSpan),
                metricBox("24h High", highSpan),
                metricBox("24h Low", lowSpan),
                metricBox("24h Vol", volSpan),
                metricBox("OI", oiSpan),
                metricBox("Funding (8h) / Countdown", fundingSpan),
                rightTools);
        return bar;
    }

    private Div metricBox(String label, Span valueSpan) {
        Div box = new Div();
        box.getStyle().set("display", "flex").set("flex-direction", "column").set("line-height", "1.2");
        Span l = new Span(label);
        l.getStyle().set("font-size", "10px").set("color", "#798290");
        valueSpan.addClassName("mono");
        valueSpan.getStyle().set("font-size", "11.5px").set("font-weight", "600").set("color", "#EAECEF");
        box.add(l, valueSpan);
        return box;
    }

    private Div buildWorkspace() {
        Div body = new Div();
        body.addClassName("dx-term-body");
        body.getStyle().set("padding-bottom", "30px");

        // Left Column: Chart + Bottom Positions
        Div leftCol = new Div();
        leftCol.addClassName("dx-term-left");

        Div chartOuter = new Div();
        chartOuter.addClassName("dx-chart-box");
        chartOuter.getStyle().set("display", "flex").set("flex-direction", "column");

        Div chartSubBar = new Div();
        chartSubBar.addClassName("dx-chart-subbar");
        Div cTabs = new Div();
        cTabs.getStyle().set("display", "flex").set("gap", "16px");
        Span t1 = new Span("TradingView");
        t1.getStyle().set("color", "#FFFFFF").set("font-weight", "600").set("border-bottom", "2px solid #8B5CF6").set("padding-bottom", "4px").set("cursor", "pointer");
        Span t2 = new Span("Delta Native Candles");
        t2.getStyle().set("color", "#00D4AA").set("font-weight", "600").set("padding-bottom", "4px").set("cursor", "pointer");
        Span t3 = new Span("Funding"); t3.getStyle().set("color", "#848E9C");
        Span t4 = new Span("Depth"); t4.getStyle().set("color", "#848E9C");

        t1.addClickListener(e -> {
            t1.getStyle().set("color", "#FFFFFF").set("border-bottom", "2px solid #8B5CF6");
            t2.getStyle().set("border-bottom", "none");
            loadTradingViewChart(currentSymbol);
        });
        t2.addClickListener(e -> {
            t2.getStyle().set("border-bottom", "2px solid #00D4AA");
            t1.getStyle().set("color", "#848E9C").set("border-bottom", "none");
            loadDeltaNativeChart(currentSymbol);
        });
        cTabs.add(t1, t2, t3, t4);

        Span stdBadge = new Span("Standard Layout  |  TradingView Live");
        stdBadge.getStyle().set("font-size", "11px").set("color", "#848E9C");
        chartSubBar.add(cTabs, stdBadge);

        chartContainer.getStyle().set("flex", "1").set("width", "100%");
        chartOuter.add(chartSubBar, chartContainer);

        // Bottom Positions / Orders Box
        Div posBox = new Div();
        posBox.addClassName("dx-positions-box");

        Div tabsBar = new Div();
        tabsBar.getStyle().set("display", "flex").set("gap", "18px").set("padding", "8px 14px")
                .set("border-bottom", "1px solid #1F242D").set("font-size", "12px").set("align-items", "center");

        wireBottomTab(posTabLabel, "POSITIONS", true);
        wireBottomTab(openOrdTab, "OPEN_ORDERS", false);
        wireBottomTab(stopOrdTab, "STOP_ORDERS", false);
        wireBottomTab(fillsTab, "FILLS", false);
        wireBottomTab(histTabLabel, "HISTORY", false);

        Span reviewLastBtn = new Span("AI Review Last Trade");
        reviewLastBtn.getStyle().set("color", "#8B5CF6").set("font-weight", "700").set("cursor", "pointer").set("margin-left", "auto");
        reviewLastBtn.addClickListener(e -> openPostMortemDialog());

        tabsBar.add(posTabLabel, openOrdTab, stopOrdTab, fillsTab, histTabLabel, reviewLastBtn);
        positionsList.getStyle().set("overflow-y", "auto").set("flex", "1").set("padding", "6px 14px");

        posBox.add(tabsBar, positionsList);
        leftCol.add(chartOuter, posBox);

        // Middle Column: 3-Column L2 Order Book with Depth Bars + Recent Trades
        Div obBox = new Div();
        obBox.addClassName("dx-ob-box");
        obBox.getStyle().set("width", "275px");

        Div obTitle = new Div();
        obTitle.getStyle().set("display", "flex").set("justify-content", "space-between").set("font-size", "12px")
                .set("font-weight", "700").set("color", "#EAECEF").set("padding-bottom", "6px");
        obTitle.add(new Span("Order Book"), styledSpan("0.5 v", "#848E9C", false));

        Div obHdr = new Div();
        obHdr.addClassName("dx-ob-grid");
        obHdr.getStyle().set("color", "#798290").set("border-bottom", "1px solid #1F242D").set("padding-bottom", "4px");
        Span h1 = new Span("Price (USD)");
        Span h2 = new Span("Size"); h2.getStyle().set("text-align", "right");
        Span h3 = new Span("Total"); h3.getStyle().set("text-align", "right");
        obHdr.add(h1, h2, h3);

        asksContainer.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "1px");

        Div midBar = new Div();
        midBar.getStyle().set("display", "flex").set("justify-content", "space-between").set("align-items", "center")
                .set("padding", "6px 4px").set("border-top", "1px solid #1F242D").set("border-bottom", "1px solid #1F242D").set("margin", "3px 0");
        obMidPrice.addClassName("mono");
        obMidPrice.getStyle().set("font-size", "15px").set("font-weight", "800").set("color", "#00D4AA");
        obMarkBadge.addClassName("mono");
        obMarkBadge.getStyle().set("font-size", "11px").set("color", "#8B5CF6").set("font-weight", "600");
        midBar.add(obMidPrice, obMarkBadge);

        bidsContainer.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "1px");

        Span rtHeader = new Span("Recent Trades");
        rtHeader.getStyle().set("font-size", "11.5px").set("color", "#EAECEF").set("font-weight", "700")
                .set("padding", "8px 0 4px 0").set("border-top", "1px solid #1F242D").set("margin-top", "6px").set("display", "block");
        recentTradesContainer.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "2px").set("overflow-y", "auto");

        obBox.add(obTitle, obHdr, asksContainer, midBar, bidsContainer, rtHeader, recentTradesContainer);

        body.add(leftCol, obBox, buildOrderEntry());
        return body;
    }

    private void wireBottomTab(Span tab, String key, boolean active) {
        tab.getStyle().set("cursor", "pointer").set("padding-bottom", "4px").set("font-weight", "600")
                .set("color", active ? "#EAECEF" : "#848E9C")
                .set("border-bottom", active ? "2px solid #8B5CF6" : "2px solid transparent");
        tab.addClickListener(e -> {
            activeBottomTab = key;
            for (Span s : List.of(posTabLabel, openOrdTab, stopOrdTab, fillsTab, histTabLabel)) {
                s.getStyle().set("color", "#848E9C").set("border-bottom", "2px solid transparent");
            }
            tab.getStyle().set("color", "#EAECEF").set("border-bottom", "2px solid #8B5CF6");
            refreshPositionsTable();
        });
    }

    private Div buildOrderEntry() {
        Div box = new Div();
        box.addClassName("dx-order-box");

        // Long / Short Toggle
        Div sideTabs = new Div();
        sideTabs.addClassName("dx-side-tabs");
        buyTabBtn = new Button("Long", e -> setSide(true));
        buyTabBtn.addClassName("dx-buy-tab");
        sellTabBtn = new Button("Short", e -> setSide(false));
        sellTabBtn.addClassName("dx-sell-tab");
        sideTabs.add(buyTabBtn, sellTabBtn);

        // Leverage Bar
        Div levBar = new Div();
        levBar.getStyle().set("display", "flex").set("justify-content", "space-between").set("align-items", "center")
                .set("background", "#1A1E26").set("border", "1px solid #2A303C").set("border-radius", "4px").set("padding", "6px 10px");
        Span levLbl = new Span("Leverage");
        levLbl.getStyle().set("font-size", "11.5px").set("color", "#848E9C");
        levBadgeSpan = new Span("20x");
        levBadgeSpan.getStyle().set("font-size", "12px").set("font-weight", "800").set("color", "#8B5CF6");
        levBar.add(levLbl, levBadgeSpan);

        Div levRow = new Div();
        levRow.getStyle().set("display", "grid").set("grid-template-columns", "repeat(5, 1fr)").set("gap", "4px");
        for (int lev : List.of(5, 10, 20, 50, 100)) {
            Button b = new Button(lev + "x", e -> {
                selectedLeverage = lev;
                levBadgeSpan.setText(lev + "x");
                updateFeePreview();
            });
            b.getStyle().set("background", "#1A1E26").set("color", "#C2C9D6").set("border", "1px solid #2A303C")
                    .set("font-size", "11px").set("padding", "3px 0").set("cursor", "pointer").set("border-radius", "3px");
            levRow.add(b);
        }

        // Limit | Market Tabs
        Div orderTypes = new Div();
        orderTypes.getStyle().set("display", "flex").set("gap", "16px").set("border-bottom", "1px solid #1F242D").set("padding-bottom", "4px");
        limitTabSpan = new Span("Limit");
        limitTabSpan.addClassName("dx-order-type-tab");
        marketTabSpan = new Span("Market");
        marketTabSpan.addClassNames("dx-order-type-tab", "active");

        limitTabSpan.addClickListener(e -> toggleOrderType(true));
        marketTabSpan.addClickListener(e -> toggleOrderType(false));
        orderTypes.add(limitTabSpan, marketTabSpan);

        // Limit Price Row (visible when Limit is active)
        limitPriceRow = new Div();
        limitPriceRow.getStyle().set("display", "none").set("gap", "6px").set("align-items", "center");
        limitPriceInput = new Input();
        limitPriceInput.setPlaceholder("Limit Price USD");
        limitPriceInput.addClassName("dx-input-dark");
        Button bestBidBtn = new Button("Best Bid", e -> limitPriceInput.setValue(String.format(Locale.US, "%.2f", latestPrice)));
        bestBidBtn.getStyle().set("background", "#252A34").set("color", "#EAECEF").set("border", "none")
                .set("padding", "7px 8px").set("font-size", "10.5px").set("border-radius", "3px").set("cursor", "pointer").set("white-space", "nowrap");
        limitPriceRow.add(limitPriceInput, bestBidBtn);

        // Margin / Quantity Input
        marginInput = new Input();
        marginInput.setPlaceholder("Enter Margin in \u20B9 (e.g. 5000)");
        marginInput.setValue("5000");
        marginInput.addClassName("dx-input-dark");
        marginInput.getElement().addEventListener("input", e -> updateFeePreview());

        // 10% 25% 50% 75% 100% Quick Pills
        Div pctRow = new Div();
        pctRow.getStyle().set("display", "grid").set("grid-template-columns", "repeat(5, 1fr)").set("gap", "4px");
        for (int pct : List.of(10, 25, 50, 75, 100)) {
            Button b = new Button(pct + "%", e -> {
                AppUser u = userService.getCurrentUser();
                if (u != null) {
                    BigDecimal amt = u.getVirtualBalanceInr()
                            .multiply(BigDecimal.valueOf(pct))
                            .divide(BigDecimal.valueOf(100), 0, RoundingMode.DOWN);
                    marginInput.setValue(amt.toPlainString());
                    updateFeePreview();
                }
            });
            b.getStyle().set("background", "#1A1E26").set("color", "#848E9C").set("border", "1px solid #252A34")
                    .set("font-size", "10px").set("padding", "3px 0").set("cursor", "pointer").set("border-radius", "3px");
            pctRow.add(b);
        }

        // Bracket Order (+ Add TP/SL)
        Div bracketHdr = new Div();
        bracketHdr.getStyle().set("display", "flex").set("justify-content", "space-between").set("align-items", "center").set("font-size", "11.5px");
        Span bLbl = new Span("Bracket Order");
        bLbl.getStyle().set("color", "#9BA3AF");
        Span addTpSl = new Span("+ Add TP/SL");
        addTpSl.getStyle().set("color", "#8B5CF6").set("font-weight", "700").set("cursor", "pointer");
        bracketHdr.add(bLbl, addTpSl);

        bracketWrap = new Div();
        bracketWrap.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "6px");
        slInput = new Input();
        slInput.setPlaceholder("Stop-Loss Price USD");
        slInput.addClassName("dx-input-dark");
        tpInput = new Input();
        tpInput.setPlaceholder("Take-Profit Price USD");
        tpInput.addClassName("dx-input-dark");
        bracketWrap.add(slInput, tpInput);

        addTpSl.addClickListener(e -> {
            boolean vis = !"none".equals(bracketWrap.getStyle().get("display"));
            bracketWrap.getStyle().set("display", vis ? "none" : "flex");
        });

        // Funds req. & Available Margin
        Div fundsRow = new Div();
        fundsRow.getStyle().set("display", "flex").set("justify-content", "space-between").set("font-size", "11.5px");
        fundsRow.add(styledSpan("Funds req.", "#848E9C", false), fundsReqSpan);

        Div availRow = new Div();
        availRow.getStyle().set("display", "flex").set("justify-content", "space-between").set("font-size", "11.5px");
        availRow.add(styledSpan("Available Margin", "#848E9C", false), availMarginSpan);

        feePreviewSpan.addClassName("mono");
        feePreviewSpan.getStyle().set("font-size", "10.5px").set("color", "#8B5CF6");

        submitOrderBtn = new Button("Long", e -> checkGuardrailAndExecute());
        submitOrderBtn.addClassName("dx-buy-tab");
        submitOrderBtn.setWidthFull();

        // Maker Only / Reduce Only + GTC
        Div optsRow = new Div();
        optsRow.getStyle().set("display", "flex").set("justify-content", "space-between").set("align-items", "center").set("font-size", "11px");
        Checkbox makerChk = new Checkbox("Maker Only");
        Checkbox reduceChk = new Checkbox("Reduce Only");
        Span gtc = styledSpan("GTC v", "#848E9C", false);
        optsRow.add(makerChk, reduceChk, gtc);

        // % Fees & Calculator Footer
        Div toolsRow = new Div();
        toolsRow.getStyle().set("display", "flex").set("gap", "14px").set("padding-top", "6px")
                .set("border-top", "1px solid #1F242D").set("font-size", "11.5px");
        Span feesLink = styledSpan("% Fees", "#9BA3AF", true);
        feesLink.getStyle().set("cursor", "pointer");
        feesLink.addClickListener(e -> Notification.show("Crypto Futures: 0.05% Taker / 0.02% Maker | Gold: 0.01% | Stocks: 0.02% (+18% GST)", 4500, Notification.Position.BOTTOM_END));

        Span calcLink = styledSpan("Calculator", "#8B5CF6", true);
        calcLink.getStyle().set("cursor", "pointer");
        calcLink.addClickListener(e -> openCalculatorDialog());
        toolsRow.add(feesLink, calcLink);

        box.add(sideTabs, levBar, levRow, orderTypes, limitPriceRow, marginInput, pctRow,
                bracketHdr, bracketWrap, fundsRow, availRow, feePreviewSpan, submitOrderBtn, optsRow, toolsRow);
        return box;
    }

    private Div buildBottomStatusBar() {
        Div footer = new Div();
        footer.addClassName("dx-footer");
        Span left = new Span("\u25CF Connected (Delta Exchange Live L2 Feed)");
        left.getStyle().set("color", "#00D4AA");

        Div right = new Div();
        right.getStyle().set("display", "flex").set("gap", "16px").set("align-items", "center");
        Span sc = styledSpan("Shortcuts  Ctrl + K", "#848E9C", false);
        sc.getStyle().set("cursor", "pointer");
        sc.addClickListener(e -> symbolPicker.focus());

        Span chat = styledSpan("Live Chat (Nectar Buddy AI)", "#8B5CF6", true);
        chat.getStyle().set("cursor", "pointer");
        chat.addClickListener(e -> openAiCoachDialog());

        right.add(sc, chat);
        footer.add(left, right);
        return footer;
    }

    private void toggleOrderType(boolean limit) {
        this.isLimitOrder = limit;
        if (limit) {
            limitTabSpan.addClassName("active");
            marketTabSpan.removeClassName("active");
            limitPriceRow.getStyle().set("display", "flex");
            limitPriceInput.setValue(String.format(Locale.US, "%.2f", latestPrice));
        } else {
            marketTabSpan.addClassName("active");
            limitTabSpan.removeClassName("active");
            limitPriceRow.getStyle().set("display", "none");
        }
        updateFeePreview();
    }

    private void updateFeePreview() {
        try {
            BigDecimal m = new BigDecimal(marginInput.getValue().trim());
            PaperTradingService.FeeBreakdown fb = tradingService.calculateFee(currentSymbol, m, selectedLeverage, isLimitOrder);
            fundsReqSpan.setText("\u20B9" + m.add(fb.totalFeeInr()));
            fundsReqSpan.getStyle().set("color", "#EAECEF").set("font-weight", "700");
            feePreviewSpan.setText(String.format("Notional: \u20B9%s | Fee (%.2f%%+GST): \u20B9%s",
                    fb.notionalInr(), fb.feeRatePct(), fb.totalFeeInr()));
        } catch (Exception e) {
            fundsReqSpan.setText("\u20B90.00");
            feePreviewSpan.setText("Enter margin to calculate real Delta fee + 18% GST.");
        }
    }

    private void openCalculatorDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Delta PnL & Liquidation Calculator");
        VerticalLayout v = new VerticalLayout();
        v.setWidth("360px");
        v.setPadding(false);

        Input entryIn = new Input(); entryIn.setPlaceholder("Entry Price USD"); entryIn.setValue(String.format(Locale.US, "%.2f", latestPrice)); entryIn.addClassName("dx-input-dark");
        Input exitIn = new Input(); exitIn.setPlaceholder("Target Exit Price USD"); exitIn.setValue(String.format(Locale.US, "%.2f", latestPrice * 1.02)); exitIn.addClassName("dx-input-dark");
        Input margIn = new Input(); margIn.setPlaceholder("Margin \u20B9"); margIn.setValue("5000"); margIn.addClassName("dx-input-dark");
        Div result = new Div("Click Calculate to see Est. PnL, ROE%, and Liquidation Price.");
        result.getStyle().set("font-size", "12.5px").set("color", "#00D4AA").set("white-space", "pre-line");

        Button calcBtn = new Button("Calculate (" + selectedLeverage + "x " + (isBuySide ? "Long" : "Short") + ")", e -> {
            try {
                double en = Double.parseDouble(entryIn.getValue().trim());
                double ex = Double.parseDouble(exitIn.getValue().trim());
                double mg = Double.parseDouble(margIn.getValue().trim());
                double diff = isBuySide ? (ex - en) / en : (en - ex) / en;
                double pnl = mg * selectedLeverage * diff;
                double roe = (pnl / mg) * 100.0;
                double liq = isBuySide ? en * (1.0 - 0.90 / selectedLeverage) : en * (1.0 + 0.90 / selectedLeverage);
                result.setText(String.format(Locale.US, "Est. Gross PnL: \u20B9%.2f (%.1f%% ROE)\nEst. Liquidation Price: $%,.2f", pnl, roe, liq));
            } catch (Exception ignored) {}
        });
        calcBtn.addClassName("dx-btn-orange");
        calcBtn.setWidthFull();
        v.add(entryIn, exitIn, margIn, calcBtn, result);
        d.add(v);
        d.open();
    }

    private void openContractDetailsDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle(currentSymbol + " Contract Specifications");
        Div body = new Div(
                "Contract: " + currentSymbol + " Perpetual\n"
                + "Settlement: Virtual INR (\u20B950,000 Paper Wallet)\n"
                + "Max Leverage: Up to 200x (BTC/ETH), 100x (Gold/Alts)\n"
                + "Taker Fee: 0.05% + 18% GST | Maker Fee: 0.02% + 18% GST\n"
                + "Funding Interval: Every 8 Hours (00:00, 08:00, 16:00 UTC)");
        body.getStyle().set("white-space", "pre-line").set("font-size", "13px").set("color", "#C2C9D6").set("line-height", "1.6");
        Button ok = new Button("Close", e -> d.close());
        ok.addClassName("dx-btn-orange");
        d.add(body);
        d.getFooter().add(ok);
        d.open();
    }

    private void checkGuardrailAndExecute() {
        boolean highLev = selectedLeverage >= 50;
        boolean noSl = slInput.getValue() == null || slInput.getValue().isBlank();
        if (highLev && noSl) {
            Dialog warn = new Dialog();
            warn.setHeaderTitle("Pre-Trade Risk Guardrail");
            Div msg = new Div("You are opening a " + selectedLeverage + "x leveraged trade WITHOUT a Stop-Loss. "
                    + "At " + selectedLeverage + "x, a " + String.format("%.1f%%", 90.0 / selectedLeverage)
                    + " adverse move liquidates your margin.");
            msg.getStyle().set("max-width", "380px").set("font-size", "13px").set("color", "#EAECEF");
            Button cancel = new Button("Add Stop-Loss First", e -> warn.close());
            cancel.addClassName("dx-btn-orange");
            Button proceed = new Button("Proceed Anyway", e -> { warn.close(); executePaperOrder(); });
            proceed.getStyle().set("background", "#2A303C").set("color", "#EAECEF").set("border", "none").set("cursor", "pointer");
            warn.add(msg);
            warn.getFooter().add(proceed, cancel);
            warn.open();
            return;
        }
        executePaperOrder();
    }

    private void executePaperOrder() {
        AppUser user = userService.getCurrentUser();
        if (user == null) return;
        try {
            BigDecimal margin = new BigDecimal(marginInput.getValue().trim());
            BigDecimal sl = slInput.getValue().isBlank() ? null : new BigDecimal(slInput.getValue().trim());
            BigDecimal tp = tpInput.getValue().isBlank() ? null : new BigDecimal(tpInput.getValue().trim());
            double execPrice = (isLimitOrder && !limitPriceInput.getValue().isBlank())
                    ? Double.parseDouble(limitPriceInput.getValue().trim())
                    : latestPrice;
            String side = isBuySide ? "LONG" : "SHORT";

            TradePosition opened = tradingService.openMarketOrder(user, currentSymbol, side, execPrice, margin, selectedLeverage, sl, tp);
            Notification.show("Filled " + (isLimitOrder ? "LIMIT " : "MARKET ") + selectedLeverage + "x " + side + " " + currentSymbol
                    + " | Fee+GST: \u20B9" + opened.getTotalChargesInr(), 3500, Notification.Position.TOP_CENTER);
            refreshWalletDisplay();
            refreshPositionsTable();
        } catch (NumberFormatException nfe) {
            Notification.show("Enter valid numbers for Margin / Price / SL / TP.", 3000, Notification.Position.TOP_CENTER);
        } catch (Exception ex) {
            Notification.show(ex.getMessage(), 3500, Notification.Position.TOP_CENTER);
        }
    }

    private void openAiCoachDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Nectar Buddy Ã¢â‚¬â€ Friendly AI Trading Coach");
        VerticalLayout body = new VerticalLayout();
        body.setWidth("480px");
        body.setPadding(false);

        Div replyBox = new Div("Hey! Ask me anything about " + currentSymbol + " (currently $" + String.format("%.2f", latestPrice)
                + "), structure, stop-loss placement, or leverage math.");
        replyBox.getStyle().set("background", "#111317").set("border", "1px solid #252A34").set("border-radius", "6px")
                .set("padding", "14px").set("font-size", "13px").set("color", "#EAECEF").set("white-space", "pre-line")
                .set("min-height", "120px").set("max-height", "260px").set("overflow-y", "auto").set("width", "100%");

        Input qInput = new Input();
        qInput.setPlaceholder("e.g., Where should I place my Stop-Loss on " + currentSymbol + "?");
        qInput.addClassName("dx-input-dark");

        Button askBtn = new Button("Ask Nectar Buddy", e -> {
            String q = qInput.getValue().trim();
            if (q.isEmpty()) return;
            replyBox.setText("Nectar Buddy is thinking...");
            String ctx = "Current Symbol: " + currentSymbol + ", Live Price: $" + latestPrice + ", Balance: " + formatBalance();
            replyBox.setText(coachService.askCoach(q, ctx));
        });
        askBtn.addClassName("dx-btn-orange");
        askBtn.setWidthFull();

        body.add(replyBox, qInput, askBtn);
        d.add(body);
        d.open();
    }

    private void openPostMortemDialog() {
        AppUser u = userService.getCurrentUser();
        List<TradePosition> closed = u != null ? tradingService.getClosedHistory(u.getEmail()) : List.of();
        TradePosition last = closed.isEmpty() ? null : closed.get(0);

        Dialog d = new Dialog();
        d.setHeaderTitle("AI Post-Trade Review");
        Div box = new Div(coachService.reviewTrade(last));
        box.getStyle().set("white-space", "pre-line").set("font-size", "13px").set("color", "#EAECEF")
                .set("max-width", "460px").set("line-height", "1.6");
        Button ok = new Button("Close", e -> d.close());
        ok.addClassName("dx-btn-orange");
        d.add(box);
        d.getFooter().add(ok);
        d.open();
    }

    private void openCoachingNotesDialog() {
        Dialog d = new Dialog();
        d.setHeaderTitle("Nectar Trading Academy Ã¢â‚¬â€ Quick Notes");
        VerticalLayout body = new VerticalLayout();
        body.setWidth("520px");
        body.setPadding(false);

        for (Map.Entry<String, String> entry : coachService.getCoachingNotes().entrySet()) {
            Div card = new Div();
            card.addClassName("delta-panel");
            card.getStyle().set("padding", "12px 14px").set("width", "100%");
            Span title = new Span(entry.getKey());
            title.getStyle().set("font-weight", "700").set("color", "#8B5CF6").set("font-size", "13.5px").set("display", "block").set("margin-bottom", "6px");
            Div text = new Div(entry.getValue());
            text.getStyle().set("white-space", "pre-line").set("font-size", "12px").set("color", "#C2C9D6").set("line-height", "1.5");
            card.add(title, text);
            body.add(card);
        }

        Button close = new Button("Back to Chart", e -> d.close());
        close.addClassName("dx-btn-orange");
        d.add(body);
        d.getFooter().add(close);
        d.open();
    }

    private void refreshPositionsTable() {
        AppUser user = userService.getCurrentUser();
        if (user == null) return;

        List<TradePosition> open = tradingService.getOpenPositions(user.getEmail());
        posTabLabel.setText("Positions (" + open.size() + ")");
        positionsList.removeAll();

        if ("HISTORY".equals(activeBottomTab) || "FILLS".equals(activeBottomTab)) {
            List<TradePosition> closed = tradingService.getClosedHistory(user.getEmail());
            if (closed.isEmpty()) { positionsList.add(emptyNote("No closed trades yet.")); return; }
            for (TradePosition p : closed) {
                BigDecimal pnl = p.getRealizedPnlInr() != null ? p.getRealizedPnlInr() : BigDecimal.ZERO;
                boolean win = pnl.compareTo(BigDecimal.ZERO) >= 0;
                Div row = new Div();
                row.getStyle().set("display", "grid").set("grid-template-columns", "14% 9% 16% 16% 17% 14% 14%")
                        .set("padding", "7px 4px").set("border-bottom", "1px solid #1C2028").set("font-size", "12px").set("align-items", "center");
                row.add(
                        styledSpan(p.getSymbol() + " " + p.getLeverage() + "x", "#EAECEF", true),
                        styledSpan(p.getSide(), "LONG".equals(p.getSide()) ? "#00D4AA" : "#FF4D6A", true),
                        styledSpan("In: $" + p.getEntryPriceUsd().setScale(2, RoundingMode.HALF_UP), "#9BA3AF", false),
                        styledSpan("Out: $" + (p.getExitPriceUsd() != null ? p.getExitPriceUsd().setScale(2, RoundingMode.HALF_UP) : "--"), "#9BA3AF", false),
                        styledSpan((win ? "+\u20B9" : "\u20B9") + pnl, win ? "#00D4AA" : "#FF4D6A", true),
                        styledSpan("Fee: \u20B9" + p.getTotalChargesInr(), "#8B5CF6", false),
                        styledSpan(p.getStatus(), "#848E9C", false)
                );
                positionsList.add(row);
            }
            return;
        }

        if ("OPEN_ORDERS".equals(activeBottomTab) || "STOP_ORDERS".equals(activeBottomTab)) {
            positionsList.add(emptyNote("All Market & Limit orders fill instantly in Paper Mode. Active SL/TP brackets are shown on your open Positions."));
            return;
        }

        if (open.isEmpty()) {
            positionsList.add(emptyNote("No open positions. Place a paper trade on the right to start learning."));
            return;
        }

        for (TradePosition p : open) {
            double livePrice = feedService.getLatest(p.getSymbol()).markPrice();
            BigDecimal uPnl = tradingService.calculateUnrealizedPnlInr(p, livePrice);
            double roe = (uPnl.doubleValue() / p.getMarginInr().doubleValue()) * 100.0;
            boolean pos = uPnl.compareTo(BigDecimal.ZERO) >= 0;

            Div row = new Div();
            row.getStyle().set("display", "grid").set("grid-template-columns", "14% 8% 12% 13% 15% 24% 14%")
                    .set("padding", "7px 4px").set("border-bottom", "1px solid #1C2028").set("font-size", "12px").set("align-items", "center");

            Button closeBtn = new Button("Close", e -> {
                TradePosition closedPos = tradingService.closePosition(p.getId(), livePrice, "CLOSED");
                Notification.show("Closed " + p.getSymbol() + " | Net PnL: \u20B9" + closedPos.getRealizedPnlInr()
                        + " | Charges: \u20B9" + closedPos.getTotalChargesInr(), 4500, Notification.Position.TOP_CENTER);
                refreshWalletDisplay();
                refreshPositionsTable();
            });
            closeBtn.getStyle().set("background", "#2A303C").set("color", "#EAECEF").set("border", "none")
                    .set("padding", "4px 10px").set("border-radius", "3px").set("font-size", "11px").set("cursor", "pointer");

            row.add(
                    styledSpan(p.getSymbol() + " " + p.getLeverage() + "x", "#EAECEF", true),
                    styledSpan(p.getSide(), "LONG".equals(p.getSide()) ? "#00D4AA" : "#FF4D6A", true),
                    styledSpan("\u20B9" + p.getMarginInr(), "#EAECEF", false),
                    styledSpan("$" + p.getEntryPriceUsd().setScale(2, RoundingMode.HALF_UP), "#9BA3AF", false),
                    styledSpan("Liq: $" + p.getLiquidationPriceUsd().setScale(2, RoundingMode.HALF_UP), "#8B5CF6", false),
                    styledSpan(String.format(Locale.US, "%s\u20B9%.2f (%.1f%%)", pos ? "+" : "", uPnl.doubleValue(), roe),
                            pos ? "#00D4AA" : "#FF4D6A", true),
                    closeBtn
            );
            positionsList.add(row);
        }
    }

    private Span styledSpan(String text, String color, boolean bold) {
        Span s = new Span(text);
        s.addClassName("mono");
        s.getStyle().set("color", color).set("font-weight", bold ? "700" : "400");
        return s;
    }

    private Div emptyNote(String text) {
        Div d = new Div(text);
        d.getStyle().set("padding", "18px").set("font-size", "12px").set("color", "#636B78").set("text-align", "center");
        return d;
    }

    private void setSide(boolean buy) {
        this.isBuySide = buy;
        if (buy) {
            buyTabBtn.removeClassName("inactive");
            sellTabBtn.removeClassName("active");
            submitOrderBtn.setText("Long " + currentSymbol);
            submitOrderBtn.getStyle().set("background", "#00D4AA").set("color", "#0B0E11");
        } else {
            buyTabBtn.addClassName("inactive");
            sellTabBtn.addClassName("active");
            submitOrderBtn.setText("Short " + currentSymbol);
            submitOrderBtn.getStyle().set("background", "#FF4D6A").set("color", "#FFFFFF");
        }
    }

    private String resolveTradingViewSymbol(String symbol) {
        if (symbol == null || symbol.isBlank()) return "BINANCE:BTCUSDT";
        String sym = symbol.toUpperCase().trim();

        // Options contracts (e.g., C-BTC-60000-241126) -> underlying spot chart
        if (sym.contains("-")) {
            String[] parts = sym.split("-");
            if (parts.length >= 2) {
                return "BINANCE:" + parts[1] + "USDT";
            }
        }

        // Exact RWA / Stock / Commodity / Special token mappings
        switch (sym) {
            case "XAUTUSD": return "OKX:XAUTUSDT";
            case "PAXGUSD": return "BINANCE:PAXGUSDT";
            case "SLVONUSD": return "TVC:SILVER";
            case "NVDABUSD": case "NVDAXUSD": return "NASDAQ:NVDA";
            case "TSLAXUSD": case "TSLABUSD": return "NASDAQ:TSLA";
            case "AAPLXUSD": case "AAPLBUSD": return "NASDAQ:AAPL";
            case "MSFTXUSD": case "MSFTBUSD": return "NASDAQ:MSFT";
            case "AMZNXUSD": case "AMZNBUSD": return "NASDAQ:AMZN";
            case "GOOGLXUSD": case "GOOGLBUSD": return "NASDAQ:GOOGL";
            case "METAXUSD": case "METABUSD": return "NASDAQ:META";
            case "COINXUSD": case "COINBUSD": return "NASDAQ:COIN";
            case "HYPEUSD": return "BYBIT:HYPEUSDT";
            case "FARTCOINUSD": return "BYBIT:FARTCOINUSDT";
            case "POPCATUSD": return "BYBIT:POPCATUSDT";
            case "KASUSD": return "BYBIT:KASUSDT";
            case "BRETTUSD": return "BYBIT:BRETTUSDT";
            case "SPXUSD": return "BYBIT:SPXUSDT";
            case "VIRTUALUSD": return "BYBIT:VIRTUALUSDT";
            case "MOGUSD": return "BYBIT:MOGUSDT";
            case "AEROUSD": return "BYBIT:AEROUSDT";
            default: break;
        }

        String base = sym.endsWith("USDT") ? sym.substring(0, sym.length() - 4)
                : (sym.endsWith("USD") ? sym.substring(0, sym.length() - 3) : sym);

        // Handle 1000-prefixed Delta contracts (e.g., 1000PEPEUSD -> PEPEUSDT)
        if (base.startsWith("1000") && base.length() > 4) {
            String stripped = base.substring(4);
            return stripped + "USDT";
        }
        // Handle Stock RWA suffix (e.g., XYZBUSD or XYZXUSD)
        if (base.endsWith("X") && base.length() >= 4) {
            return base.substring(0, base.length() - 1);
        }

        // Major coins on Binance; all others omit exchange prefix so TradingView auto-resolves across Bybit/OKX/MEXC/Gate/KuCoin
        if (List.of("BTC", "ETH", "SOL", "XRP", "BNB", "DOGE", "ADA", "AVAX", "SUI", "LINK", "DOT", "LTC", "BCH", "UNI", "AAVE", "NEAR", "APT", "ARB", "OP", "TRX", "TON", "SHIB", "PEPE", "WIF", "BONK", "FLOKI", "FET", "RENDER", "TAO", "WLD", "ENA", "JUP", "PYTH", "SEI", "TIA", "INJ", "ATOM", "FIL", "ICP").contains(base)) {
            return "BINANCE:" + base + "USDT";
        }
        return base + "USDT";
    }

    private void loadTradingViewChart(String symbol) {
        chartContainer.removeAll();
        String tvSym = resolveTradingViewSymbol(symbol);
        String url = "https://s.tradingview.com/widgetembed/?symbol=" + tvSym
                + "&interval=15&theme=dark&style=1&locale=en&toolbar_bg=%2313161C"
                + "&enable_publishing=false&hide_side_toolbar=false&allow_symbol_change=true"
                + "&studies=MASimple%40tv-basicstudies&studies=RSI%40tv-basicstudies";

        IFrame chartFrame = new IFrame(url);
        chartFrame.setSizeFull();
        chartFrame.getStyle().set("border", "none");
        chartContainer.add(chartFrame);
    }

    private void loadDeltaNativeChart(String symbol) {
        chartContainer.removeAll();
        String candlesJson = feedService.fetchDeltaCandlesJson(symbol, "15m");
        String html = """
            <!DOCTYPE html>
            <html>
            <head>
              <meta charset="utf-8"/>
              <script src="https://unpkg.com/lightweight-charts@4.2.0/dist/lightweight-charts.standalone.production.js"></script>
              <style>html,body,#chart{margin:0;padding:0;width:100%;height:100%;background:#10141D;overflow:hidden;font-family:sans-serif;}</style>
            </head>
            <body>
              <div id="chart"></div>
              <script>
                const data = %s;
                const el = document.getElementById('chart');
                if (!data || data.length === 0) {
                  el.innerHTML = '<div style="color:#848E9C;padding:40px;text-align:center;">No historical candles returned by Delta Exchange for %s yet.</div>';
                } else {
                  const chart = LightweightCharts.createChart(el, {
                    layout: { background: { color: '#10141D' }, textColor: '#848E9C' },
                    grid: { vertLines: { color: '#1C2028' }, horzLines: { color: '#1C2028' } },
                    timeScale: { timeVisible: true, borderColor: '#252A34' },
                    rightPriceScale: { borderColor: '#252A34' }
                  });
                  const series = chart.addCandlestickSeries({
                    upColor: '#00D4AA', downColor: '#FF4D6A',
                    borderVisible: false, wickUpColor: '#00D4AA', wickDownColor: '#FF4D6A'
                  });
                  series.setData(data);
                  chart.timeScale().fitContent();
                  window.addEventListener('resize', () => chart.applyOptions({ width: el.clientWidth, height: el.clientHeight }));
                }
              </script>
            </body>
            </html>
            """.formatted(candlesJson, symbol);

        IFrame frame = new IFrame();
        frame.setSizeFull();
        frame.getStyle().set("border", "none");
        frame.getElement().setAttribute("srcdoc", html);
        chartContainer.add(frame);
    }

    private void updateUI(MarketTick tick) {
        if (tick == null) return;
        this.latestPrice = tick.markPrice();
        String priceStr = String.format(Locale.US, "$%,.2f", tick.markPrice());
        markPriceSpan.setText(priceStr);
        obMidPrice.setText(priceStr);
        obMarkBadge.setText("M " + String.format(Locale.US, "%,.2f", tick.markPrice() * 0.9999));

        boolean pos = tick.change24hPct() >= 0;
        changeSpan.setText(String.format(Locale.US, "%+.2f%%", tick.change24hPct()));
        changeSpan.getStyle().set("color", pos ? "#00D4AA" : "#FF4D6A");
        indexSpan.setText(String.format(Locale.US, "%,.2f", tick.markPrice() * 0.9998));
        highSpan.setText(String.format(Locale.US, "$%,.2f", tick.high24h()));
        lowSpan.setText(String.format(Locale.US, "$%,.2f", tick.low24h()));
        volSpan.setText("$1.82B");
        oiSpan.setText("$39.4M");
        fundingSpan.setText(String.format(Locale.US, "%.4f%% / %s", tick.fundingRate(), getFundingCountdown()));
        fundingSpan.getStyle().set("color", "#00D4AA");

        // 3-Column Order Book with Depth Bars
        asksContainer.removeAll();
        double askCum = 0;
        double askMax = tick.asks().stream().mapToDouble(MarketTick.OrderBookLevel::size).sum();
        for (MarketTick.OrderBookLevel lvl : tick.asks()) {
            askCum += lvl.size();
            asksContainer.add(buildObRow(lvl.price(), lvl.size(), askCum, askMax, true));
        }

        bidsContainer.removeAll();
        double bidCum = 0;
        double bidMax = tick.bids().stream().mapToDouble(MarketTick.OrderBookLevel::size).sum();
        for (MarketTick.OrderBookLevel lvl : tick.bids()) {
            bidCum += lvl.size();
            bidsContainer.add(buildObRow(lvl.price(), lvl.size(), bidCum, bidMax, false));
        }
    }

    private Div buildObRow(double price, double size, double cum, double max, boolean isAsk) {
        Div r = new Div();
        r.addClassNames("dx-ob-grid", "mono");
        double pct = max > 0 ? Math.min(100.0, (cum / max) * 100.0) : 10.0;
        Div bar = new Div();
        bar.addClassName(isAsk ? "dx-ob-ask-bar" : "dx-ob-bid-bar");
        bar.getStyle().set("width", String.format(Locale.US, "%.1f%%", pct));

        Span p = styledSpan(String.format(Locale.US, "%,.2f", price), isAsk ? "#FF4D6A" : "#00D4AA", false);
        Span s = styledSpan(String.format(Locale.US, "%.3f", size), "#EAECEF", false);
        s.getStyle().set("text-align", "right");
        Span t = styledSpan(String.format(Locale.US, "%.3f", cum), "#848E9C", false);
        t.getStyle().set("text-align", "right");

        r.add(bar, p, s, t);
        r.addClickListener(e -> {
            toggleOrderType(true);
            limitPriceInput.setValue(String.format(Locale.US, "%.2f", price));
        });
        return r;
    }

    private String getFundingCountdown() {
        ZonedDateTime now = ZonedDateTime.now(ZoneOffset.UTC);
        int nextHour = ((now.getHour() / 8) + 1) * 8;
        ZonedDateTime next = now.withHour(0).withMinute(0).withSecond(0).plusHours(nextHour);
        Duration d = Duration.between(now, next);
        return String.format("%02dh:%02dm:%02ds", d.toHours(), d.toMinutesPart(), d.toSecondsPart());
    }

    private void refreshRecentTrades() {
        recentTradesContainer.removeAll();
        List<DeltaMarketFeedService.TradePrint> prints = feedService.fetchRecentTrades(currentSymbol);
        for (DeltaMarketFeedService.TradePrint tp : prints) {
            Div r = new Div();
            r.addClassNames("dx-ob-grid", "mono");
            Span p = styledSpan(String.format(Locale.US, "%,.2f", tp.price()), tp.buyerMaker() ? "#00D4AA" : "#FF4D6A", false);
            Span s = styledSpan(String.format(Locale.US, "%.3f", tp.size()), "#EAECEF", false);
            s.getStyle().set("text-align", "right");
            Span tm = styledSpan(tp.timeStr(), "#636B78", false);
            tm.getStyle().set("text-align", "right");
            r.add(p, s, tm);
            recentTradesContainer.add(r);
        }
    }

    private void refreshWalletDisplay() {
        availMarginSpan.setText(formatBalance());
    }

    private String formatBalance() {
        AppUser user = userService.getCurrentUser();
        double bal = user != null ? user.getVirtualBalanceInr().doubleValue() : 50000.00;
        NumberFormat nf = NumberFormat.getCurrencyInstance(Locale.of("en", "IN"));
        return nf.format(bal);
    }
}