package com.nectarexchange.ui;

import com.nectarexchange.coach.OllamaCoachService;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.checkbox.Checkbox;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.PermitAll;

@Route(value = "settings", layout = MainLayout.class)
@PageTitle("Settings | Nectar Exchange")
@PermitAll
public class SettingsView extends Div {

    public SettingsView(OllamaCoachService coachService) {
        setWidthFull();
        getStyle().set("padding", "24px 32px").set("max-width", "900px").set("margin", "0 auto");

        Span title = new Span("Platform & Learning Settings");
        title.getStyle().set("font-size", "20px").set("font-weight", "800").set("color", "#FFFFFF").set("display", "block").set("margin-bottom", "16px");

        // Risk Guardrails Card
        Div riskCard = new Div();
        riskCard.addClassName("delta-panel");
        riskCard.getStyle().set("padding", "18px 22px").set("margin-bottom", "14px");
        Span rTitle = new Span("Risk Management & Guardrails");
        rTitle.getStyle().set("font-size", "14px").set("font-weight", "700").set("color", "#8B5CF6").set("display", "block").set("margin-bottom", "10px");

        Checkbox guardrailChk = new Checkbox("Warn before opening >= 50x leverage trades without a Stop-Loss", true);
        Checkbox autoSlChk = new Checkbox("Auto-execute Stop-Loss, Take-Profit & Liquidation on live Delta ticks", true);
        Checkbox feeChk = new Checkbox("Deduct real Delta Exchange fees (0.05% Taker / 0.01% Gold / 0.02% Stocks) + 18% GST", true);
        feeChk.setReadOnly(true);

        Div chkWrap = new Div(guardrailChk, autoSlChk, feeChk);
        chkWrap.getStyle().set("display", "flex").set("flex-direction", "column").set("gap", "8px");
        riskCard.add(rTitle, chkWrap);

        // Local Ollama AI Card
        Div aiCard = new Div();
        aiCard.addClassName("delta-panel");
        aiCard.getStyle().set("padding", "18px 22px").set("margin-bottom", "14px");
        Span aTitle = new Span("Local Ollama AI Mentor (http://localhost:11434)");
        aTitle.getStyle().set("font-size", "14px").set("font-weight", "700").set("color", "#00D4AA").set("display", "block").set("margin-bottom", "8px");

        Div statusOut = new Div("Click 'Test Local Ollama' to verify your local LLM connection.");
        statusOut.getStyle().set("font-size", "12.5px").set("color", "#9BA3AF").set("margin-bottom", "10px").set("white-space", "pre-line");

        Button testBtn = new Button("Test Local Ollama Connection", e -> {
            String resp = coachService.askCoach("Say hello in one short sentence as Nectar Buddy!", "Connection test");
            statusOut.setText(resp);
            Notification.show("Ollama test completed!", 2500, Notification.Position.BOTTOM_END);
        });
        testBtn.addClassName("dx-btn-orange");
        aiCard.add(aTitle, statusOut, testBtn);

        add(title, riskCard, aiCard);
    }
}