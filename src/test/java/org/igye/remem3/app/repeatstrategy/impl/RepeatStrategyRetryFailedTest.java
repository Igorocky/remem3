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

class RepeatStrategyRetryFailedTest {
    private Instant nextHistTime = Instant.now().plusSeconds(3600);

    @Test
    void getRoundStats_counts_failed_tasks_in_each_round() {
        //given
        RepeatStrategyRetryFailed strategy = makeStrategy(Stream.generate(this::makeTask).limit(3).toList());

        //round 1
        assertStats(strategy, 3, 0, 0);
        answerNextTask(strategy, false);
        assertStats(strategy, 2, 1, 0);
        answerNextTask(strategy, false);
        assertStats(strategy, 1, 2, 0);
        answerNextTask(strategy, true);
        assertStats(strategy, 0, 2, 1);

        //round 2
        Task task = strategy.getNextTasks().orElseThrow().getFirst();
        assertStats(strategy, 2, 0, 1);
        answer(task, false);
        assertStats(strategy, 1, 1, 1);
        answerNextTask(strategy, true);
        assertStats(strategy, 0, 1, 2);

        //round 3
        task = strategy.getNextTasks().orElseThrow().getFirst();
        assertStats(strategy, 1, 0, 2);
        answer(task, true);
        assertStats(strategy, 0, 0, 3);
        Assertions.assertEquals(Optional.empty(), strategy.getNextTasks());
    }

    @Test
    void getRoundStats_takes_into_account_history_which_existed_before_the_start() {
        //given
        Task failedTask = makeTask();
        answer(failedTask, false);
        Task passedTask = makeTask();
        answer(passedTask, true);

        //when
        RepeatStrategyRetryFailed strategy = makeStrategy(List.of(failedTask, passedTask, makeTask()));

        //then
        assertStats(strategy, 1, 1, 1);
    }

    private RepeatStrategyRetryFailed makeStrategy(List<Task> tasks) {
        return new RepeatStrategyRetryFailed(new UtilsImpl(new ObjectMapper()), tasks, Instant.MIN, 0.3);
    }

    private void assertStats(RepeatStrategyRetryFailed strategy, long toBeAsked, long failed, long passed) {
        RepeatStrategyRetryFailed.RoundStats stats = strategy.getRoundStats();
        Assertions.assertEquals(toBeAsked, stats.getToBeAsked(), "toBeAsked");
        Assertions.assertEquals(failed, stats.getFailed(), "failed");
        Assertions.assertEquals(passed, stats.getPassed(), "passed");
    }

    private void answerNextTask(RepeatStrategyRetryFailed strategy, boolean passed) {
        answer(strategy.getNextTasks().orElseThrow().getFirst(), passed);
    }

    private void answer(Task task, boolean passed) {
        org.igye.remem3.app.dto.Task baseTask = ((TaskImpl) task).getBaseTask();
        baseTask.getCard().getHistory().add(
            HistRec.builder()
                .time(nextHistTime)
                .strategy(RepeatStrategyType.RETRY_FAILED)
                .taskType(baseTask.getTaskType().getCode())
                .mark(passed ? BigDecimal.ONE : BigDecimal.ZERO)
                .notes("")
                .build()
        );
        nextHistTime = nextHistTime.plusSeconds(1);
    }

    private Task makeTask() {
        Card.FillGaps card = Card.FillGaps.builder().history(new ArrayList<>()).build();
        return new TaskImpl(
            new org.igye.remem3.app.dto.Task(card, card.getTaskTypes().getFirst()),
            Instant.MIN,
            RepeatStrategyType.RETRY_FAILED
        );
    }
}
