package com.nectarexchange.ui;

import com.nectarexchange.feed.DeltaMarketFeedService;
import com.nectarexchange.feed.MarketTick;
import com.nectarexchange.service.UserService;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.textfield.EmailField;
import com.vaadin.flow.component.textfield.PasswordField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import java.util.Locale;

@Route("register")
@PageTitle("Create Account | Nectar Exchange")
@AnonymousAllowed
public class RegisterView extends Div {

    public RegisterView(UserService userService, DeltaMarketFeedService feedService) {
        addClassName("nx-login-page");

        Div orb1 = new Div();
        orb1.addClassName("nx-orb-orange");
        Div orb2 = new Div();
        orb2.addClassName("nx-orb-green");

        // Live Market Ticker Pill
        Div ticker = new Div();
        ticker.addClassNames("nx-login-ticker", "mono");
        MarketTick btc = feedService.getLatest("BTCUSD");
        MarketTick eth = feedService.getLatest("ETHUSD");
        MarketTick sol = feedService.getLatest("SOLUSD");

        Span liveDot = new Span();
        liveDot.addClassName("nx-live-dot");
        ticker.add(
                liveDot,
                tickerItem("BTC", btc.markPrice(), btc.change24hPct()),
                tickerItem("ETH", eth.markPrice(), eth.change24hPct()),
                tickerItem("SOL", sol.markPrice(), sol.change24hPct())
        );

        // Glassmorphic Register Card
        Div card = new Div();
        card.addClassName("nx-login-card");

        Html brandHeader = new Html("""
            <div style="text-align:center;margin-bottom:4px;">
              <div style="display:inline-flex;align-items:center;gap:10px;margin-bottom:8px;">
                <svg width="34" height="34" viewBox="0 0 32 32" fill="none">
                  <defs>
                    <linearGradient id="nxGradAuth" x1="0" y1="0" x2="32" y2="32" gradientUnits="userSpaceOnUse">
                      <stop offset="0%" stop-color="#8B5CF6"/>
                      <stop offset="100%" stop-color="#06B6D4"/>
                    </linearGradient>
                  </defs>
                  <polygon points="16,2 28,9 28,23 16,30 4,23 4,9" fill="url(#nxGradAuth)" fill-opacity="0.2" stroke="url(#nxGradAuth)" stroke-width="2.2"/>
                  <path d="M11 22V10L21 22V10" stroke="#FFFFFF" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>
                </svg>
                <span style="font-size:22px;font-weight:800;color:#FFFFFF;letter-spacing:-0.3px;">Create Account</span>
              </div>
              <div style="font-size:12.5px;color:#848E9C;">Get \u20B950,000 virtual margin instantly</div>
            </div>
        """);

        Div errorBanner = new Div();
        errorBanner.getStyle()
                .set("display", "none")
                .set("background", "rgba(246, 70, 93, 0.14)")
                .set("border", "1px solid rgba(246, 70, 93, 0.4)")
                .set("color", "#FF4D6A")
                .set("padding", "9px 12px")
                .set("border-radius", "6px")
                .set("font-size", "12px")
                .set("text-align", "center");

        TextField fullName = new TextField("Full Name");
        fullName.setPlaceholder("Chinmaya Baki");
        fullName.setWidthFull(); fullName.setValueChangeMode(ValueChangeMode.EAGER);

        EmailField email = new EmailField("Email Address");
        email.setPlaceholder("trader@nectar.exchange");
        email.setWidthFull(); email.setValueChangeMode(ValueChangeMode.EAGER);

        PasswordField password = new PasswordField("Password");
        password.setPlaceholder("Minimum 6 characters");
        password.setWidthFull(); password.setValueChangeMode(ValueChangeMode.EAGER);

        PasswordField confirmPassword = new PasswordField("Confirm Password");
        confirmPassword.setPlaceholder("Re-enter password");
        confirmPassword.setWidthFull(); confirmPassword.setValueChangeMode(ValueChangeMode.EAGER);

        Button registerBtn = new Button("Create Trading Account", e -> {
            String nameVal = fullName.getValue() == null ? "" : fullName.getValue().trim();
            String emailVal = email.getValue() == null ? "" : email.getValue().trim().toLowerCase(Locale.ROOT);
            String passVal = password.getValue() == null ? "" : password.getValue();
            String confVal = confirmPassword.getValue() == null ? "" : confirmPassword.getValue();

            if (nameVal.isEmpty() || !emailVal.contains("@") || !emailVal.contains(".")) {
                showError(errorBanner, "Please enter a valid name and email address.");
                return;
            }
            if (passVal.length() < 6) {
                showError(errorBanner, "Password must be at least 6 characters.");
                return;
            }
            if (!passVal.equals(confVal)) {
                showError(errorBanner, "Passwords do not match.");
                return;
            }

            try {
                userService.registerLocalUser(emailVal, nameVal, passVal);
                UI.getCurrent().navigate("login?registered=true");
            } catch (Exception ex) {
                showError(errorBanner, ex.getMessage() != null ? ex.getMessage() : "Account with this email already exists.");
            }
        });
        registerBtn.addClassName("nx-submit-btn");
        registerBtn.getStyle().set("margin-top", "6px");

        Div loginPrompt = new Div();
        loginPrompt.getStyle().set("text-align", "center").set("font-size", "12.5px").set("color", "#848E9C").set("margin-top", "4px");
        Anchor loginLink = new Anchor("/login", "Sign In");
        loginLink.getStyle().set("color", "#8B5CF6").set("font-weight", "700").set("text-decoration", "none").set("margin-left", "6px");
        loginPrompt.add(new Span("Already have an account?"), loginLink);

        card.add(brandHeader, errorBanner, fullName, email, password, confirmPassword, registerBtn, loginPrompt);
        add(orb1, orb2, ticker, card);
    }

    private void showError(Div banner, String msg) {
        banner.setText(msg);
        banner.getStyle().set("display", "block");
    }

    private Span tickerItem(String sym, double price, double chg) {
        Span s = new Span(String.format(Locale.US, "%s $%,.2f (%+.2f%%)", sym, price, chg));
        s.getStyle().set("color", chg >= 0 ? "#00D4AA" : "#FF4D6A").set("font-weight", "600");
        return s;
    }
}