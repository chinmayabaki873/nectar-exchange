package com.nectarexchange.ui;

import com.nectarexchange.coach.OllamaCoachService;
import com.nectarexchange.model.AppUser;
import com.nectarexchange.service.UserService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.html.Span;

import java.util.List;
import java.util.concurrent.CompletableFuture;

public class NectarBuddyDrawer extends Div {

    private final OllamaCoachService coachService;
    private final UserService userService;
    private final Div drawer = new Div();
    private final Div messagesBox = new Div();
    private final Input input = new Input();
    private boolean isOpen = false;

    public NectarBuddyDrawer(OllamaCoachService coachService, UserService userService) {
        this.coachService = coachService;
        this.userService = userService;

        // Floating Action Button
        Div fab = new Div();
        fab.addClassName("nb-fab");
        fab.setText("Nectar Buddy AI");
        fab.addClickListener(e -> toggle());

        // Slide-over Drawer
        drawer.addClassName("nb-drawer");

        // Header
        Div hdr = new Div();
        hdr.addClassName("nb-header");
        Div titleWrap = new Div();
        Span title = new Span("Nectar Buddy AI Copilot");
        title.getStyle().set("font-weight", "800").set("font-size", "13.5px").set("color", "#FFFFFF").set("display", "block");
        Span sub = new Span("Live Portfolio + Delta Feed + Local Ollama");
        sub.getStyle().set("font-size", "10.5px").set("color", "#00D4AA").set("display", "block");
        titleWrap.add(title, sub);

        Div hdrBtns = new Div();
        hdrBtns.getStyle().set("display", "flex").set("gap", "8px").set("align-items", "center");
        Span clearBtn = new Span("Clear");
        clearBtn.getStyle().set("font-size", "11px").set("color", "#848E9C").set("cursor", "pointer");
        clearBtn.addClickListener(e -> {
            AppUser u = userService.getCurrentUser();
            if (u != null) coachService.clearHistory(u.getEmail());
            messagesBox.removeAll();
            addAiBubble("Chat cleared! Ask me to audit your positions, size a trade, or quiz you.");
        });
        Span closeBtn = new Span("X");
        closeBtn.getStyle().set("font-size", "13px").set("font-weight", "800").set("color", "#EAECEF").set("cursor", "pointer").set("padding", "2px 6px");
        closeBtn.addClickListener(e -> toggle());
        hdrBtns.add(clearBtn, closeBtn);
        hdr.add(titleWrap, hdrBtns);

        // 1-Click Super-Prompt Chips
        Div chips = new Div();
        chips.addClassName("nb-chips");
        List<String> prompts = List.of(
                "Audit My Open Positions",
                "Safe Size Calculator",
                "Live BTCUSD Brief",
                "Fix My Trading Leaks",
                "Quick Pop Quiz"
        );
        for (String p : prompts) {
            Span chip = new Span(p);
            chip.addClassName("nb-chip");
            chip.addClickListener(e -> sendMessage(p));
            chips.add(chip);
        }

        // Messages Area
        messagesBox.addClassName("nb-messages");
        addAiBubble("Hey! I'm Nectar Buddy, your live AI trading copilot.\nI can see your virtual \u20B950,000 wallet, open positions, fees, and live Delta Exchange prices. Tap any quick chip above or ask me anything!");

        // Input Bar
        Div inputBar = new Div();
        inputBar.addClassName("nb-input-bar");
        input.setPlaceholder("Ask Nectar Buddy anything...");
        input.addClassName("dx-input-dark");
        input.getElement().addEventListener("keydown", e -> {
            if ("Enter".equals(e.getEventData().path("event.key").asText(""))) {
                sendMessage(input.getValue());
            }
        }).addEventData("event.key");

        Button sendBtn = new Button("Send", e -> sendMessage(input.getValue()));
        sendBtn.addClassName("dx-btn-orange");
        inputBar.add(input, sendBtn);

        drawer.add(hdr, chips, messagesBox, inputBar);
        add(fab, drawer);
    }

    public void toggle() {
        isOpen = !isOpen;
        if (isOpen) drawer.addClassName("open");
        else drawer.removeClassName("open");
    }

    private void sendMessage(String text) {
        if (text == null || text.trim().isEmpty()) return;
        String q = text.trim();
        input.setValue("");

        Div userBubble = new Div(q);
        userBubble.addClassName("nb-msg-user");
        messagesBox.add(userBubble);

        Div thinking = addAiBubble("Analyzing your live portfolio & market data...");
        scrollToBottom();

        AppUser currentUser = userService.getCurrentUser();
        UI ui = UI.getCurrent();

        CompletableFuture.supplyAsync(() -> coachService.chatWithPortfolio(currentUser, q))
                .thenAccept(reply -> ui.access(() -> {
                    thinking.setText(reply);
                    scrollToBottom();
                }));
    }

    private Div addAiBubble(String text) {
        Div b = new Div(text);
        b.addClassName("nb-msg-ai");
        messagesBox.add(b);
        return b;
    }

    private void scrollToBottom() {
        messagesBox.getElement().executeJs("this.scrollTop = this.scrollHeight;");
    }
}