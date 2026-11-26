package com.nectarexchange.ui;

import com.nectarexchange.coach.OllamaCoachService;
import com.nectarexchange.coach.TradingAcademyService;
import com.nectarexchange.model.AppUser;
import com.nectarexchange.model.LearningProgress;
import com.nectarexchange.service.UserService;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.html.Input;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.radiobutton.RadioButtonGroup;
import com.vaadin.flow.router.PageTitle;
import com.vaadin.flow.router.Route;
import jakarta.annotation.security.PermitAll;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Route(value = "academy", layout = MainLayout.class)
@PageTitle("30-Day Trading Academy | Nectar Exchange")
@PermitAll
public class AcademyView extends Div {

    private final TradingAcademyService academyService;
    private final OllamaCoachService coachService;
    private final UserService userService;

    private int activeDay = 1;
    private final Div sidebar = new Div();
    private final Div lessonPane = new Div();
    private final Span masteryLabel = new Span();
    private final Div progressBarFill = new Div();

    public AcademyView(TradingAcademyService academyService, OllamaCoachService coachService, UserService userService) {
        this.academyService = academyService;
        this.coachService = coachService;
        this.userService = userService;

        setWidthFull();
        getStyle().set("flex", "1").set("display", "flex").set("flex-direction", "column").set("background", "#090B10");

        add(buildMasteryHeader(), buildBody());
        renderSidebar();
        renderDay(activeDay);
    }

    private Div buildMasteryHeader() {
        Div hdr = new Div();
        hdr.getStyle().set("padding", "16px 24px").set("background", "#10141D").set("border-bottom", "1px solid #1F242D");

        Div top = new Div();
        top.getStyle().set("display", "flex").set("justify-content", "space-between").set("align-items", "center").set("margin-bottom", "8px");

        Span title = new Span("Nectar 30-Day Trading Academy (0% -> 85% Real-World Mastery)");
        title.getStyle().set("font-size", "16px").set("font-weight", "800").set("color", "#FFFFFF");

        masteryLabel.addClassName("mono");
        masteryLabel.getStyle().set("font-size", "14px").set("font-weight", "800").set("color", "#00D4AA");
        top.add(title, masteryLabel);

        Div track = new Div();
        track.getStyle().set("width", "100%").set("height", "8px").set("background", "#1F242D").set("border-radius", "4px").set("overflow", "hidden");
        progressBarFill.getStyle().set("height", "100%").set("background", "linear-gradient(90deg, #8B5CF6, #00D4AA)").set("transition", "width 0.3s ease");
        track.add(progressBarFill);

        hdr.add(top, track);
        return hdr;
    }

    private Div buildBody() {
        Div grid = new Div();
        grid.getStyle().set("display", "grid").set("grid-template-columns", "280px 1fr").set("flex", "1").set("min-height", "0");

        sidebar.getStyle().set("background", "#111317").set("border-right", "1px solid #1F242D")
                .set("overflow-y", "auto").set("padding", "12px").set("max-height", "calc(100vh - 125px)");

        lessonPane.getStyle().set("padding", "22px 28px").set("overflow-y", "auto").set("max-height", "calc(100vh - 125px)");

        grid.add(sidebar, lessonPane);
        return grid;
    }

    private void renderSidebar() {
        sidebar.removeAll();
        AppUser u = userService.getCurrentUser();
        LearningProgress prog = u != null ? academyService.getOrCreateProgress(u.getEmail()) : new LearningProgress("guest");
        Set<Integer> done = prog.getCompletedDays();

        masteryLabel.setText("Mastery: " + prog.getMasteryPercent() + "% / 85%  (" + done.size() + "/30 Days | " + prog.getXpPoints() + " XP)");
        progressBarFill.getStyle().set("width", (done.size() * 100.0 / 30.0) + "%");

        for (TradingAcademyService.DayLesson d : academyService.getCurriculum()) {
            Div item = new Div();
            boolean isDone = done.contains(d.day());
            boolean isActive = d.day() == activeDay;
            item.getStyle().set("padding", "9px 10px").set("border-radius", "4px").set("margin-bottom", "4px")
                    .set("cursor", "pointer").set("font-size", "12px")
                    .set("background", isActive ? "rgba(229,122,53,0.16)" : "transparent")
                    .set("border", isActive ? "1px solid #8B5CF6" : "1px solid transparent")
                    .set("color", isActive ? "#FFFFFF" : "#9BA3AF");
            item.setText((isDone ? "[DONE] " : "") + "Day " + d.day() + ": " + d.title());
            item.addClickListener(e -> {
                activeDay = d.day();
                renderSidebar();
                renderDay(d.day());
            });
            sidebar.add(item);
        }
    }

    private void renderDay(int dayNum) {
        lessonPane.removeAll();
        TradingAcademyService.DayLesson lesson = academyService.getDay(dayNum);

        Span week = new Span(lesson.weekLabel().toUpperCase() + "  â€¢  DAY " + lesson.day());
        week.getStyle().set("font-size", "11px").set("font-weight", "700").set("color", "#8B5CF6").set("display", "block");

        Span title = new Span(lesson.title());
        title.getStyle().set("font-size", "22px").set("font-weight", "800").set("color", "#FFFFFF").set("display", "block").set("margin", "4px 0 14px 0");

        Div bodyCard = new Div(lesson.lessonBody());
        bodyCard.addClassName("delta-panel");
        bodyCard.getStyle().set("padding", "16px 18px").set("font-size", "14px").set("line-height", "1.65").set("color", "#EAECEF").set("margin-bottom", "14px");

        Div missionCard = new Div();
        missionCard.getStyle().set("background", "rgba(14,203,129,0.08)").set("border", "1px solid rgba(14,203,129,0.3)")
                .set("border-radius", "6px").set("padding", "12px 16px").set("margin-bottom", "18px")
                .set("display", "flex").set("justify-content", "space-between").set("align-items", "center");
        Span mText = new Span("Today's Practical Mission: " + lesson.mission());
        mText.getStyle().set("font-size", "13px").set("color", "#00D4AA").set("font-weight", "600");
        Button goTrade = new Button("Open Terminal >", e -> UI.getCurrent().navigate("trade/BTCUSD"));
        goTrade.addClassName("dx-btn-orange");
        missionCard.add(mText, goTrade);

        // 3-Question Quiz
        Span qHeader = new Span("Quick Mastery Quiz (Pass to Unlock Progress)");
        qHeader.getStyle().set("font-size", "15px").set("font-weight", "700").set("color", "#FFFFFF").set("display", "block").set("margin-bottom", "10px");

        List<RadioButtonGroup<String>> groups = new ArrayList<>();
        Div quizWrap = new Div();
        for (int i = 0; i < lesson.quiz().size(); i++) {
            TradingAcademyService.QuizQuestion q = lesson.quiz().get(i);
            Div qCard = new Div();
            qCard.addClassName("delta-panel");
            qCard.getStyle().set("padding", "14px").set("margin-bottom", "10px");

            Span qText = new Span((i + 1) + ". " + q.prompt());
            qText.getStyle().set("font-weight", "600").set("font-size", "13.5px").set("color", "#EAECEF").set("display", "block").set("margin-bottom", "8px");

            RadioButtonGroup<String> rbg = new RadioButtonGroup<>();
            rbg.setItems(q.options());
            groups.add(rbg);

            qCard.add(qText, rbg);
            quizWrap.add(qCard);
        }

        Div feedbackBox = new Div();
        feedbackBox.getStyle().set("white-space", "pre-line").set("font-size", "13px").set("margin", "10px 0");

        Button submitQuiz = new Button("Submit Quiz & Claim Day " + lesson.day(), e -> {
            int correct = 0;
            StringBuilder fb = new StringBuilder();
            for (int i = 0; i < lesson.quiz().size(); i++) {
                TradingAcademyService.QuizQuestion q = lesson.quiz().get(i);
                String picked = groups.get(i).getValue();
                if (picked != null && picked.equals(q.options().get(q.correctIndex()))) {
                    correct++;
                } else {
                    fb.append("Q").append(i + 1).append(" Tip: ").append(q.explanation()).append("\n");
                }
            }
            if (correct == lesson.quiz().size()) {
                AppUser u = userService.getCurrentUser();
                if (u != null) academyService.completeDay(u.getEmail(), lesson.day());
                feedbackBox.getStyle().set("color", "#00D4AA");
                feedbackBox.setText("Perfect 3/3! Day " + lesson.day() + " completed (+100 XP). Your mastery score increased!");
                renderSidebar();
            } else {
                feedbackBox.getStyle().set("color", "#FF4D6A");
                feedbackBox.setText("You got " + correct + "/3. Review these friendly tips and try again:\n" + fb);
            }
        });
        submitQuiz.addClassName("dx-btn-orange");

        // Friendly Nectar Buddy AI Tutor Box
        Div buddyBox = new Div();
        buddyBox.addClassName("delta-panel");
        buddyBox.getStyle().set("padding", "16px").set("margin-top", "20px");
        Span bTitle = new Span("Ask Nectar Buddy (Friendly Ollama AI Tutor)");
        bTitle.getStyle().set("font-weight", "700").set("color", "#00D4AA").set("font-size", "14px").set("display", "block").set("margin-bottom", "8px");

        Div bReply = new Div("Hey! Stuck on Day " + lesson.day() + " (" + lesson.title() + ")? Ask me to explain it with a simple real-life example!");
        bReply.getStyle().set("font-size", "13px").set("color", "#C2C9D6").set("white-space", "pre-line").set("margin-bottom", "10px");

        Input bInput = new Input();
        bInput.setPlaceholder("Ask Nectar Buddy anything about " + lesson.title() + "...");
        bInput.addClassName("dx-input-dark");
        bInput.getStyle().set("margin-bottom", "8px");

        Button bAsk = new Button("Ask Nectar Buddy", e -> {
            String q = bInput.getValue().trim();
            if (q.isEmpty()) return;
            bReply.setText("Nectar Buddy is thinking...");
            bReply.setText(coachService.askCoach(q, "Lesson Day " + lesson.day() + ": " + lesson.title() + " - " + lesson.lessonBody()));
        });
        bAsk.addClassName("dx-btn-orange");
        buddyBox.add(bTitle, bReply, bInput, bAsk);

        lessonPane.add(week, title, bodyCard, missionCard, qHeader, quizWrap, submitQuiz, feedbackBox, buddyBox);
    }
}