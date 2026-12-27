package org.igye.remem3.app.taskstate.impl;

import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.igye.remem3.app.CardUtils;
import org.igye.remem3.app.FormattedTextRenderer;
import org.igye.remem3.app.dto.Card;
import org.igye.remem3.app.dto.HistRec;
import org.igye.remem3.app.dto.OutputFormat;
import org.igye.remem3.app.dto.RepeatStrategyType;
import org.igye.remem3.app.dto.TaskType;
import org.igye.remem3.app.taskstate.TaskResult;
import org.igye.remem3.app.taskstate.TaskState;
import org.igye.remem3.html.HtmlBuilder;
import org.igye.remem3.html.HtmlElem;
import org.igye.remem3.html.HtmlTag;
import org.igye.remem3.utils.Utils;
import org.igye.remem3.web.RequestParams;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static java.lang.String.format;

public class TaskStateTranslate extends HtmlBuilder implements TaskState {
    protected static final String PAR_USER_ANS = "TaskStateTranslate_PAR_USER_ANS";
    protected static final String ACT_SUBMIT_ANSWER = "TaskStateTranslate_ACT_SUBMIT_ANSWER";
    protected static final String ACT_SHOW_EXAMPLE = "TaskStateTranslate_ACT_SHOW_EXAMPLE";
    protected static final String ACT_SHOW_ANS = "TaskStateTranslate_ACT_SHOW_ANS";
    protected static final String ACT_COMPLETE_TASK = "TaskStateTranslate_ACT_COMPLETE_TASK";
    protected static final String ACT_COMPLETE_TASK_WITH_MARK = "TaskStateTranslate_ACT_COMPLETE_TASK_WITH_MARK";

    private final FormattedTextRenderer formattedTextRenderer = new FormattedTextRenderer();
    private final Clock clock;
    private final Utils utils;
    private final Card.Translate card;
    private final TaskType.Translate taskType;
    private final RepeatStrategyType taskSelectedByStrategy;
    private final List<String> cardErrors;
    private final String textToTranslate;
    private final OutputFormat textToTranslateFormat;
    private final String example;
    private final String example2;
    private final String expAnswer;
    private final OutputFormat expAnswerFormat;
    private final boolean exactMatch;

    private boolean hasMissingAnswer;
    private String userAnswer;
    private Optional<Boolean> userAnswerIsCorrect = Optional.empty();
    private Optional<HistRec> histRec = Optional.empty();
    private boolean showExample;
    private boolean showAnswer;

    private boolean showAnswerRequested;

    public TaskStateTranslate(
        Clock clock, Utils utils, CardUtils cardUtils,
        Card.Translate card, TaskType.Translate taskType, RepeatStrategyType taskSelectedByStrategy
    ) {
        this.clock = clock;
        this.utils = utils;
        this.card = card;
        this.taskType = taskType;
        this.taskSelectedByStrategy = taskSelectedByStrategy;
        cardErrors = new ArrayList<>(cardUtils.validateCard(card));
        if (CollectionUtils.isNotEmpty(cardErrors)) {
            textToTranslate = null;
            textToTranslateFormat = null;
            example = null;
            example2 = null;
            expAnswer = null;
            expAnswerFormat = null;
            exactMatch = false;
            return;
        }
        if (card.getLang1().equals(taskType.getLangFrom()) && card.getLang2().equals(taskType.getLangTo())) {
            textToTranslate = card.getText1();
            textToTranslateFormat = card.getText1OutputFormat();
            example = card.getExample1();
            example2 = card.getExample2();
            expAnswer = card.getText2().replace("\r", "");
            expAnswerFormat = card.getText2OutputFormat();
            exactMatch = card.isExactMatch2();
        } else if (card.getLang2().equals(taskType.getLangFrom()) && card.getLang1().equals(taskType.getLangTo())) {
            textToTranslate = card.getText2();
            textToTranslateFormat = card.getText2OutputFormat();
            example = card.getExample2();
            example2 = card.getExample1();
            expAnswer = card.getText1().replace("\r", "");
            expAnswerFormat = card.getText1OutputFormat();
            exactMatch = card.isExactMatch1();
        } else {
            cardErrors.add(format(
                "Languages from the task %s->%s don't match languages in the card %s<->%s.",
                taskType.getLangFrom(), taskType.getLangTo(), card.getLang1(), card.getLang2()
            ));
            textToTranslate = null;
            textToTranslateFormat = null;
            example = null;
            example2 = null;
            expAnswer = null;
            expAnswerFormat = null;
            exactMatch = false;
        }
    }

    @Override
    public TaskResult processUserInput(RequestParams params) {
        if (CollectionUtils.isNotEmpty(cardErrors)) {
            return new TaskResult();
        }
        showAnswerRequested = false;
        TaskResult res = new TaskResult();
        hasMissingAnswer = false;
        if (
            params.hasParam(ACT_SUBMIT_ANSWER)
                || params.hasParam(ACT_SHOW_EXAMPLE)
                || params.hasParam(ACT_SHOW_ANS)
                || params.hasParam(ACT_COMPLETE_TASK)
                || params.hasKeyValueParam(ACT_COMPLETE_TASK_WITH_MARK)
        ) {
            userAnswer = params.getParam(PAR_USER_ANS).trim().replace("\r", "");
            hasMissingAnswer = exactMatch && StringUtils.isBlank(userAnswer);
            userAnswerIsCorrect = exactMatch
                ? (hasMissingAnswer ? Optional.empty() : Optional.of(expAnswer.equals(userAnswer)))
                : Optional.empty();
            if (
                histRec.isEmpty()
                    &&
                    (
                        userAnswerIsCorrect.isPresent()
                            || params.hasParam(ACT_SHOW_ANS) || params.hasParam(ACT_SHOW_EXAMPLE)
                    )
            ) {
                BigDecimal mark = (params.hasParam(ACT_SHOW_ANS) || params.hasParam(ACT_SHOW_EXAMPLE))
                    ? BigDecimal.ZERO
                    : BigDecimal.valueOf(userAnswerIsCorrect.get() ? 1 : 0);
                String notes = params.hasParam(ACT_SHOW_ANS)
                    ? utils.makeExpectedActualPair("", "<<<show_answer>>>")
                    : (
                    params.hasParam(ACT_SHOW_EXAMPLE)
                    ? utils.makeExpectedActualPair("", "<<<show_example>>>")
                    : userAnswerIsCorrect.get() ? "" : utils.makeExpectedActualPair(expAnswer, userAnswer)
                );
                histRec = Optional.of(
                    HistRec.builder()
                        .time(clock.instant())
                        .strategy(taskSelectedByStrategy)
                        .taskType(taskType.getCode())
                        .mark(mark)
                        .notes(notes)
                        .build()
                );
                res.setHistRec(histRec);
            }
            if (params.hasParam(ACT_SUBMIT_ANSWER)) {
                showAnswer = showAnswer || !exactMatch || userAnswerIsCorrect.orElse(false);
            }
            if (params.hasParam(ACT_SHOW_ANS)) {
                showAnswer = true;
                showAnswerRequested = true;
            }
            if (params.hasParam(ACT_SHOW_EXAMPLE)) {
                showExample = true;
            }
            if (params.hasParam(ACT_COMPLETE_TASK)) {
                res.setCompleted(true);
            }
            if (params.hasKeyValueParam(ACT_COMPLETE_TASK_WITH_MARK)) {
                res.setCompleted(true);
                if (histRec.isEmpty()) {
                    histRec = Optional.of(
                        HistRec.builder()
                            .time(clock.instant())
                            .strategy(taskSelectedByStrategy)
                            .taskType(taskType.getCode())
                            .mark(BigDecimal.valueOf(params.getKeyValueParamLong(ACT_COMPLETE_TASK_WITH_MARK)))
                            .notes(utils.makeExpectedActualPair("<<<assessed_by_user>>>", userAnswer))
                            .build()
                    );
                    res.setHistRec(histRec);
                }
            }
        }
        return res;
    }

    @Override
    public boolean isHistoryUpdated() {
        return histRec.isPresent();
    }

    @Override
    public HtmlElem render() {
        if (CollectionUtils.isNotEmpty(cardErrors)) {
            return rndErrors(cardErrors);
        }
        if (userAnswer == null) {
            userAnswer = "";
        }
        return frag(
            div(text(format("%s -> %s", taskType.getLangFrom(), taskType.getLangTo()))),
            br(),
            div(formattedTextRenderer.render(textToTranslate, textToTranslateFormat)),
            br(),
            div(rndUserAnswer()),
            br(),
            (hasMissingAnswer && !showAnswerRequested)
                ? div("color:red;margin-bottom:20px;", text("Please provide an answer."))
                : null,
            br(),
            div(rndButtons()),
            br(),
            div(rndAnswerAndNote())
        );
    }

    private HtmlElem rndUserAnswer() {
        List<HtmlElem> content = new ArrayList<>();
        content.add(div(text(exactMatch ? "= " : "~ ")).attr("style", "display:inline; vertical-align: top;"));
        HtmlTag inpText;
        if (Strings.CS.contains(expAnswer, "\n")) {
            inpText = textarea(PAR_USER_ANS, userAnswer, 150, 10)
                .onkeydown(String.format("preventDefaultOnEnterAction(event,false,true,\"%s\")", ACT_SUBMIT_ANSWER))
                .attr("autofocus", "");
        } else {
            inpText = inpText(PAR_USER_ANS, userAnswer, ACT_SUBMIT_ANSWER).autofocus()
                .attr("size", "150");
        }
        inpText = inpText.attr("spellcheck", "false").attr("class", "border-on-focus font-family-monospace");
        content.add(inpText);
        if (!exactMatch && showAnswer || userAnswerIsCorrect.orElse(false)) {
            inpText.disabled();
            content.add(inpHidden(PAR_USER_ANS, userAnswer));
        }
        return frag(content);
    }

    private HtmlElem rndAnswerAndNote() {
        List<HtmlElem> content = new ArrayList<>();
        if (showAnswer) {
            content.add(h4(text("Answer")));
            content.add(formattedTextRenderer.render(expAnswer, expAnswerFormat));
        }
        if (showAnswer || showExample) {
            if (StringUtils.isNotBlank(example)) {
                content.add(h4(text("Example")));
                content.add(pre(text(example)));
            }
            if (StringUtils.isNotBlank(example2)) {
                content.add(h4(text("Example")));
                content.add(pre(text(example2)));
            }
        }
        if (showAnswer && StringUtils.isNotBlank(card.getNotes())) {
            content.add(h4(text("Notes")));
            content.add(pre(text(card.getNotes())));
        }
        return frag(content);
    }

    private HtmlElem rndButtons() {
        ArrayList<HtmlElem> content = new ArrayList<>();
        if (!showAnswer) {
            if (!showExample && StringUtils.isNotBlank(example)) {
                content.add(
                    inpSubmit(ACT_SHOW_EXAMPLE, "Show example")
                        .attr("style", format("background-color: %s;", ORANGE)).attr("class", "border-on-focus")
                );
            }
            content.add(
                inpSubmit(ACT_SHOW_ANS, "Show answer")
                    .attr("style", format("background-color: %s;", ORANGE)).attr("class", "border-on-focus")
            );
        } else {
            if (exactMatch && userAnswerIsCorrect.orElse(false) || !exactMatch && histRec.isPresent()) {
                content.add(frag(
                    inpSubmit(ACT_COMPLETE_TASK, "Next task")
                        .attr("style", format("background-color: %s;", GREEN)).attr("class", "border-on-focus")
                        .attr("autofocus", "")
                ));
            }
            if (!exactMatch && histRec.isEmpty()) {
                String parMark0 = keyValueParam(ACT_COMPLETE_TASK_WITH_MARK, 0);
                String parMark1 = keyValueParam(ACT_COMPLETE_TASK_WITH_MARK, 1);
                content.add(table(List.of(
                    List.of(
                        inpSubmit(parMark0, "Incorrect")
                            .attr("style", format("background-color: %s;", RED)).attr("class", "border-on-focus")
                            .attr("autofocus", ""),
                        inpSubmit(parMark1, "Correct")
                            .attr("style", format("background-color: %s;", GREEN)).attr("class", "border-on-focus")
                    )
                )));
            }
        }
        if (!exactMatch && !showAnswer || exactMatch && !userAnswerIsCorrect.orElse(false)) {
            content.add(inpSubmit(ACT_SUBMIT_ANSWER, "Submit answer").attr("class", "border-on-focus"));
        }
        return frag(content);
    }
}
