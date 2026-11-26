package com.nectarexchange.ui;

import com.nectarexchange.coach.TradingAcademyService;
import com.nectarexchange.model.AppUser;
import com.nectarexchange.model.LearningProgress;
import com.nectarexchange.model.TradePosition;
import com.nectarexchange.service.PaperTradingService;
import com.nectarexchange.service.UserService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.PermitAll;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

@Route(value = "profile", layout = MainLayout.class)
@PageTitle("Profile | Nectar Exchange")
@PermitAll
public class ProfileView extends Div {

    public ProfileView(UserService userService,
                       PaperTradingService tradingService,
                       TradingAcademyService academyService) {
        setWidthFull();
        getStyle().set("padding", "24px 32px").set("max-width", "1100px").set("margin", "0 auto");

        AppUser user = userService.getCurrentUser();
        String name = user != null && user.getFullName() != null ? user.getFullName() : "Nectar Trader";
        String email = user != null ? user.getEmail() : "trader@nectarexchange.in";
        String provider = user != null && user.getAuthProvider() != null ? user.getAuthProvider() : "LOCAL";
        double bal = user != null ? user.getVirtualBalanceInr().doubleValue() : 50000.0;
        String balFmt = NumberFormat.getCurrencyInstance(Locale.of("en", "IN")).format(bal);

        List<TradePosition> closed = user != null ? tradingService.getClosedHistory(email) : List.of();
        BigDecimal netPnl = closed.stream()
                .map(p -> p.getRealizedPnlInr() != null ? p.getRealizedPnlInr() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalFees = closed.stream()
                .map(TradePosition::getTotalChargesInr)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long wins = closed.stream()
                .filter(p -> p.getRealizedPnlInr() != null && p.getRealizedPnlInr().compareTo(BigDecimal.ZERO) > 0)
                .count();
        double winRate = closed.isEmpty() ? 0.0 : (wins * 100.0 / closed.size());

        LearningProgress prog = user != null ? academyService.getOrCreateProgress(email) : new LearningProgress(email);

        // Header Card
        Div hdr = new Div();
        hdr.addClassName("delta-panel");
        hdr.getStyle().set("padding", "22px 24px").set("display", "flex").set("justify-content", "space-between")
                .set("align-items", "center").set("margin-bottom", "18px");

        Div userInfo = new Div();
        Span nSpan = new Span(name);
        nSpan.getStyle().set("font-size", "20px").set("font-weight", "800").set("color", "#FFFFFF").set("display", "block");
        Span eSpan = new Span(email + "  â€¢  Auth: " + provider + "  â€¢  Paper-Trading Account");
        eSpan.getStyle().set("font-size", "12.5px").set("color", "#848E9C").set("margin-top", "4px").set("display", "block");
        userInfo.add(nSpan, eSpan);

        Div actions = new Div();
        actions.getStyle().set("display", "flex").set("gap", "10px");
        Button resetBtn = new Button("Reset Wallet to \u20B950,000", e -> {
            if (user != null) {
                userService.resetVirtualBalance(user);
                Notification.show("Virtual balance reset to \u20B950,000.00!", 3000, Notification.Position.TOP_CENTER);
                UI.getCurrent().getPage().reload();
            }
        });
        resetBtn.addClassName("dx-btn-orange");
        Button settingsBtn = new Button("Account Settings", e -> UI.getCurrent().navigate("settings"));
        settingsBtn.getStyle().set("background", "#1E222B").set("color", "#EAECEF").set("border", "1px solid #2A303C")
                .set("border-radius", "4px").set("padding", "7px 14px").set("cursor", "pointer");
        actions.add(resetBtn, settingsBtn);

        hdr.add(userInfo, actions);

        // Stats Grid
        Div grid = new Div();
        grid.getStyle().set("display", "grid").set("grid-template-columns", "repeat(4, 1fr)").set("gap", "14px").set("margin-bottom", "18px");
        grid.add(
                statCard("Virtual Balance", balFmt, "#EAECEF"),
                statCard("Net Realized PnL", (netPnl.compareTo(BigDecimal.ZERO) >= 0 ? "+\u20B9" : "\u20B9") + netPnl,
                        netPnl.compareTo(BigDecimal.ZERO) >= 0 ? "#00D4AA" : "#FF4D6A"),
                statCard("Win Rate", String.format(Locale.US, "%.1f%% (%d trades)", winRate, closed.size()), "#00D4AA"),
                statCard("Total Fees + 18% GST", "\u20B9" + totalFees, "#8B5CF6")
        );

        // Academy Mastery Card
        Div acadCard = new Div();
        acadCard.addClassName("delta-panel");
        acadCard.getStyle().set("padding", "20px 24px").set("display", "flex").set("justify-content", "space-between").set("align-items", "center");

        Div acadLeft = new Div();
        Span aTitle = new Span("30-Day Trading Academy Mastery: " + prog.getMasteryPercent() + "% / 85%");
        aTitle.getStyle().set("font-size", "16px").set("font-weight", "800").set("color", "#00D4AA").set("display", "block");
        Span aSub = new Span("Completed " + prog.getCompletedDays().size() + " of 30 daily lessons & quizzes  â€¢  " + prog.getXpPoints() + " XP earned");
        aSub.getStyle().set("font-size", "12.5px").set("color", "#848E9C").set("margin-top", "4px").set("display", "block");
        acadLeft.add(aTitle, aSub);

        Button contBtn = new Button("Continue Academy >", e -> UI.getCurrent().navigate("academy"));
        contBtn.addClassName("dx-btn-orange");
        acadCard.add(acadLeft, contBtn);

        add(hdr, grid, acadCard);
    }

    private Div statCard(String label, String val, String color) {
        Div c = new Div();
        c.addClassName("delta-panel");
        c.getStyle().set("padding", "16px 18px");
        Span l = new Span(label);
        l.getStyle().set("font-size", "11.5px").set("color", "#848E9C").set("display", "block");
        Span v = new Span(val);
        v.addClassName("mono");
        v.getStyle().set("font-size", "18px").set("font-weight", "800").set("color", color).set("margin-top", "6px").set("display", "block");
        c.add(l, v);
        return c;
    }
}