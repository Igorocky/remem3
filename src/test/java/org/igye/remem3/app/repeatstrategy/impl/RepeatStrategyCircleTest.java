package org.igye.remem3.app.repeatstrategy.impl;

import org.igye.remem3.app.dto.Card;
import org.igye.remem3.app.dto.HistRec;
import org.igye.remem3.app.dto.RepeatStrategyType;
import org.igye.remem3.app.repeatstrategy.Task;
import org.igye.remem3.utils.impl.UtilsImpl;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

class RepeatStrategyCircleTest {

    @Test
    void progress_is_correct_in_each_round_and_after_completion() {
        //given
        RepeatStrategyCircle strategy = makeStrategy(makeTasks(2), Optional.of(2));

        //round 1
        assertProgress(strategy, false, "1/2", "1/2");
        answerNextTask(strategy);
        assertProgress(strategy, true, "1/2", "1/2");
        assertProgress(strategy, false, "1/2", "2/2");
        answerNextTask(strategy);
        assertProgress(strategy, true, "1/2", "2/2");

        //round 2
        assertProgress(strategy, false, "2/2", "1/2");
        answerNextTask(strategy);
        assertProgress(strategy, true, "2/2", "1/2");
        assertProgress(strategy, false, "2/2", "2/2");
        answerNextTask(strategy);
        assertProgress(strategy, true, "2/2", "2/2");

        //completed
        Assertions.assertEquals(Optional.empty(), strategy.getNextTasks());
        assertProgress(strategy, false, "2/2", "2/2");
    }

    @Test
    void progress_does_not_exceed_number_of_rounds_if_history_is_longer() {
        //given
        List<Task> tasks = makeTasks(2);
        for (int i = 0; i < 3; i++) {
            tasks.forEach(this::answer);
        }

        //when
        RepeatStrategyCircle strategy = makeStrategy(tasks, Optional.of(1));

        //then
        assertProgress(strategy, false, "1/1", "2/2");
        assertProgress(strategy, true, "1/1", "2/2");
    }

    @Test
    void progress_is_correct_if_there_are_no_tasks() {
        assertProgress(makeStrategy(List.of(), Optional.empty()), false, "1", "0/0");
        assertProgress(makeStrategy(List.of(), Optional.of(1)), false, "1/1", "0/0");
    }

    private RepeatStrategyCircle makeStrategy(List<Task> tasks, Optional<Integer> numOfRounds) {
        return new RepeatStrategyCircle(
            new UtilsImpl(new ObjectMapper()), tasks, Instant.MIN, 0.3, numOfRounds
        );
    }

    private void assertProgress(
        RepeatStrategyCircle strategy, boolean historyUpdated, String round, String roundProgress
    ) {
        Assertions.assertEquals(
            "CIRCLE: \nRound: %s\nRound progress: %s".formatted(round, roundProgress),
            strategy.renderLessParams(historyUpdated).toString()
        );
    }

    private void answerNextTask(RepeatStrategyCircle strategy) {
        answer(strategy.getNextTasks().orElseThrow().getFirst());
    }

    private void answer(Task task) {
        org.igye.remem3.app.dto.Task baseTask = ((TaskImpl) task).getBaseTask();
        baseTask.getCard().getHistory().add(
            HistRec.builder()
                .time(Instant.now())
                .strategy(RepeatStrategyType.CIRCLE)
                .taskType(baseTask.getTaskType().getCode())
                .mark(BigDecimal.ONE)
                .notes("")
                .build()
        );
    }

    private List<Task> makeTasks(int count) {
        return Stream.generate(this::makeTask).limit(count).toList();
    }

    private Task makeTask() {
        Card.FillGaps card = Card.FillGaps.builder().history(new ArrayList<>()).build();
        return new TaskImpl(
            new org.igye.remem3.app.dto.Task(card, card.getTaskTypes().getFirst()),
            Instant.MIN,
            RepeatStrategyType.CIRCLE
        );
    }
}
