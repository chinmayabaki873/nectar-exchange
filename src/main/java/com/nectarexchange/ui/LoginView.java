package com.nectarexchange.ui;

import com.nectarexchange.feed.DeltaMarketFeedService;
import com.nectarexchange.feed.MarketTick;
import com.vaadin.flow.component.Html;
import com.vaadin.flow.component.html.Anchor;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.router.BeforeEnterEvent;
import com.vaadin.flow.router.BeforeEnterObserver;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.auth.AnonymousAllowed;

import java.util.Locale;

@Route("login")
@PageTitle("Sign In | Nectar Exchange")
@AnonymousAllowed
public class LoginView extends Div implements BeforeEnterObserver {

    private final Div errorBanner = new Div();

    public LoginView(DeltaMarketFeedService feedService) {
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

        // Glassmorphic Login Card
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
                <span style="font-size:22px;font-weight:800;color:#FFFFFF;letter-spacing:-0.3px;">Nectar Exchange</span>
              </div>
              <div style="font-size:12.5px;color:#848E9C;">Institutional Crypto & RWA Paper-Trading Terminal</div>
            </div>
        """);

        errorBanner.getStyle()
                .set("display", "none")
                .set("background", "rgba(246, 70, 93, 0.14)")
                .set("border", "1px solid rgba(246, 70, 93, 0.4)")
                .set("color", "#FF4D6A")
                .set("padding", "9px 12px")
                .set("border-radius", "6px")
                .set("font-size", "12px")
                .set("text-align", "center");

        // Continue with Google OAuth2
        Anchor googleBtn = new Anchor("/oauth2/authorization/google", "");
        googleBtn.addClassName("nx-google-btn");
        googleBtn.getElement().setAttribute("router-ignore", true);
        googleBtn.add(new Html("""
            <span style="display:inline-flex;align-items:center;gap:10px;">
              <svg width="18" height="18" viewBox="0 0 48 48">
                <path fill="#EA4335" d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5z"/>
                <path fill="#4285F4" d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.26 5.48-4.78 7.18l7.73 6c4.51-4.18 7.09-10.36 7.09-17.65z"/>
                <path fill="#FBBC05" d="M10.53 28.59c-.48-1.45-.76-2.99-.76-4.59s.27-3.14.76-4.59l-7.98-6.19C.92 16.46 0 20.12 0 24c0 3.88.92 7.54 2.56 10.78l7.97-6.19z"/>
                <path fill="#34A853" d="M24 48c6.48 0 11.93-2.13 15.89-5.81l-7.73-6c-2.15 1.45-4.92 2.3-8.16 2.3-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48z"/>
              </svg>
              <span>Continue with Google</span>
            </span>
        """));

        Div divider = new Div(new Span("or sign in with email"));
        divider.addClassName("nx-divider");

        // Native Spring Security form POST to /login
        Html loginForm = new Html("""
            <form method="post" action="/login" style="display:flex;flex-direction:column;gap:12px;">
              <div>
                <label style="display:block;font-size:11.5px;color:#9BA3AF;margin-bottom:5px;font-weight:600;">Email Address</label>
                <input name="username" type="email" required placeholder="trader@nectar.exchange"
                       style="width:100%;box-sizing:border-box;padding:10px 12px;border-radius:7px;background:#11141A;border:1px solid #2A303C;color:#FFFFFF;font-size:13px;outline:none;"/>
              </div>
              <div>
                <label style="display:block;font-size:11.5px;color:#9BA3AF;margin-bottom:5px;font-weight:600;">Password</label>
                <input name="password" type="password" required placeholder="Ã¢â‚¬Â¢Ã¢â‚¬Â¢Ã¢â‚¬Â¢Ã¢â‚¬Â¢Ã¢â‚¬Â¢Ã¢â‚¬Â¢Ã¢â‚¬Â¢Ã¢â‚¬Â¢"
                       style="width:100%;box-sizing:border-box;padding:10px 12px;border-radius:7px;background:#11141A;border:1px solid #2A303C;color:#FFFFFF;font-size:13px;outline:none;"/>
              </div>
              <button type="submit" class="nx-submit-btn">Sign In to Terminal</button>
            </form>
        """);

        Div footerNote = new Div(new Span("Start with \u20B950,000 Virtual Margin  \u2022  Zero Real-Money Risk"));
        footerNote.getStyle().set("text-align", "center").set("font-size", "11px").set("color", "#636B78").set("margin-top", "4px");

        Div signupPrompt = new Div();
        signupPrompt.getStyle().set("text-align", "center").set("font-size", "12.5px").set("color", "#848E9C").set("margin-top", "2px");
        Anchor signupLink = new Anchor("/register", "Create Account");
        signupLink.getStyle().set("color", "#8B5CF6").set("font-weight", "700").set("text-decoration", "none").set("margin-left", "6px");
        signupPrompt.add(new Span("New to Nectar Exchange?"), signupLink);

        card.add(brandHeader, errorBanner, googleBtn, divider, loginForm, signupPrompt, footerNote);
        add(orb1, orb2, ticker, card);
    }

    private Span tickerItem(String sym, double price, double chg) {
        Span s = new Span(String.format(Locale.US, "%s $%,.2f (%+.2f%%)", sym, price, chg));
        s.getStyle().set("color", chg >= 0 ? "#00D4AA" : "#FF4D6A").set("font-weight", "600");
        return s;
    }

    @Override
    public void beforeEnter(BeforeEnterEvent event) {
        var params = event.getLocation().getQueryParameters().getParameters();
        if (params.containsKey("registered")) {
            errorBanner.setText("Account created! Sign in with your email and password.");
            errorBanner.getStyle()
                    .set("display", "block")
                    .set("background", "rgba(14, 203, 129, 0.14)")
                    .set("border", "1px solid rgba(14, 203, 129, 0.4)")
                    .set("color", "#00D4AA");
        } else if (params.containsKey("error")) {
            errorBanner.setText("Invalid email/password, or Google OAuth2 credentials are not configured yet.");
            errorBanner.getStyle().set("display", "block");
        }
    }
}