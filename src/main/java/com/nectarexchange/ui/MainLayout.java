package com.nectarexchange.ui;

import com.nectarexchange.coach.OllamaCoachService;
import com.nectarexchange.model.AppUser;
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
import com.vaadin.flow.router.RouterLayout;
import com.vaadin.flow.spring.security.AuthenticationContext;
import jakarta.annotation.security.PermitAll;

import java.text.NumberFormat;
import java.util.Locale;

@PermitAll
public class MainLayout extends Div implements RouterLayout {

    private final UserService userService;
    private final AuthenticationContext authContext;
    private final Span walletPill = new Span();

    public MainLayout(UserService userService,
                      AuthenticationContext authContext,
                      OllamaCoachService coachService) {
        this.userService = userService;
        this.authContext = authContext;

        setSizeFull();
        getStyle().set("display", "flex").set("flex-direction", "column")
                .set("min-height", "100vh").set("background", "#090B10");

        add(buildConstantTopBar(), new NectarBuddyDrawer(coachService, userService));
        refreshWallet();
    }

    private Div buildConstantTopBar() {
        Div nav = new Div();
        nav.addClassName("dx-nav");
        nav.getStyle().set("position", "sticky").set("top", "0").set("z-index", "100");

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
              <span style="font-size:10px;font-weight:700;color:#9BA3AF;border-left:1px solid #2A303C;padding-left:7px;letter-spacing:0.6px;">INDIA</span>
            </div>
        """);
        logo.getElement().addEventListener("click", e -> UI.getCurrent().navigate("markets"));

        Span rwa = navLink("RWA Tokens", () -> UI.getCurrent().navigate("trade/PAXGUSD"));
        Span newTag = new Span("New");
        newTag.addClassName("dx-new-tag");
        rwa.add(newTag);

        Span academy = navLink("30-Day Academy", () -> UI.getCurrent().navigate("academy"));
        academy.getStyle().set("color", "#00D4AA").set("font-weight", "700");

        Input quickJump = new Input();
        quickJump.setPlaceholder("Jump to coin (e.g. BTCUSD)");
        quickJump.addClassName("dx-search-box");
        quickJump.getStyle().set("width", "185px");
        quickJump.getElement().addEventListener("keydown", e -> {
            String key = e.getEventData().path("event.key").asText("");
            String val = e.getEventData().path("element.value").asText("").trim().toUpperCase();
            if ("Enter".equals(key) && !val.isEmpty()) {
                UI.getCurrent().navigate("trade/" + val);
            }
        }).addEventData("event.key").addEventData("element.value");

        left.add(logo,
                navLink("Markets", () -> UI.getCurrent().navigate("markets")),
                navLink("Futures", () -> UI.getCurrent().navigate("trade/BTCUSD")),
                navLink("Options", () -> UI.getCurrent().navigate("options")),
                rwa,
                academy,
                quickJump);

        Div right = new Div();
        right.addClassName("dx-nav-right");

        Button addFunds = new Button("Add Funds", e -> openVirtualFundsModal());
        addFunds.addClassName("dx-btn-orange");

        walletPill.addClassNames("dx-wallet-pill", "mono");
        walletPill.addClickListener(e -> openVirtualFundsModal());

        Span profileBtn = navLink("Profile", () -> UI.getCurrent().navigate("profile"));
        Span settingsBtn = navLink("Settings", () -> UI.getCurrent().navigate("settings"));
        Span logoutBtn = navLink("Sign Out", authContext::logout);

        right.add(addFunds, walletPill, profileBtn, settingsBtn, logoutBtn);
        nav.add(left, right);
        return nav;
    }

    private Span navLink(String label, Runnable action) {
        Span s = new Span(label);
        s.addClassName("dx-nav-item");
        s.addClickListener(e -> action.run());
        return s;
    }

    public void refreshWallet() {
        AppUser user = userService.getCurrentUser();
        double bal = user != null ? user.getVirtualBalanceInr().doubleValue() : 50000.00;
        NumberFormat nf = NumberFormat.getCurrencyInstance(Locale.of("en", "IN"));
        walletPill.setText(nf.format(bal));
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
                refreshWallet();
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
}