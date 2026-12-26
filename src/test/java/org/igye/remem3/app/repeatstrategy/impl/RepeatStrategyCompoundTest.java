package org.igye.remem3.app.repeatstrategy.impl;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.tuple.Pair;
import org.igye.remem3.app.controllers.exercise.HasBaseTask;
import org.igye.remem3.app.dto.Card;
import org.igye.remem3.app.dto.RepeatStrategyType;
import org.igye.remem3.app.dto.TaskType;
import org.igye.remem3.app.repeatstrategy.Hist;
import org.igye.remem3.app.repeatstrategy.HistRec;
import org.igye.remem3.app.repeatstrategy.RepeatStrategy;
import org.igye.remem3.app.repeatstrategy.Task;
import org.igye.remem3.utils.impl.UtilsImpl;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

class RepeatStrategyCompoundTest {
    private final UtilsImpl utils = new UtilsImpl(new ObjectMapper());

    @Test
    void getNextTasks_returns_empty_if_all_strategies_return_empty() {
        //given
        RepeatStrategy str1 = new RepeatStrategyCircle(
            utils, makeTasks(5, "1"), Instant.MIN, 0.3, Optional.of(1)
        );
        RepeatStrategy str2 = new RepeatStrategyCircle(
            utils, makeTasks(2, "2"), Instant.MIN, 0.3, Optional.of(1)
        );
        RepeatStrategy str3 = new RepeatStrategyCircle(
            utils, makeTasks(3, "3"), Instant.MIN, 0.3, Optional.of(1)
        );
        RepeatStrategyCompound compound = new RepeatStrategyCompound(List.of(
            Pair.of(1, str1), Pair.of(1, str2), Pair.of(1, str3)
        ));
        int maxCnt = 100;
        int cnt = 0;

        //when
        Optional<List<Task>> nextTasksOpt = compound.getNextTasks();
        while (nextTasksOpt.isPresent() && cnt < maxCnt) {
            List<Task> nextTasks = nextTasksOpt.get();
            cnt += nextTasks.size();
            nextTasks.forEach(t -> t.getHist().getRecords().add(makeHistRec()));
            nextTasksOpt = compound.getNextTasks();
        }

        //then
        Assertions.assertEquals(10, cnt);
    }

    @Test
    void getNextTasks_returns_tasks_with_specified_probability() {
        //given
        RepeatStrategy str1 = new RepeatStrategyCircle(
            utils, makeTasks(5, "1"), Instant.MIN, 0.3, Optional.empty()
        );
        RepeatStrategy str2 = new RepeatStrategyCircle(
            utils, makeTasks(2, "2"), Instant.MIN, 0.3, Optional.empty()
        );
        RepeatStrategy str3 = new RepeatStrategyCircle(
            utils, makeTasks(3, "3"), Instant.MIN, 0.3, Optional.empty()
        );
        RepeatStrategyCompound compound = new RepeatStrategyCompound(List.of(
            Pair.of(10, str1), Pair.of(30, str2), Pair.of(60, str3)
        ));
        int maxCnt = 10_000;
        int cnt = 0;
        Map<String, AtomicInteger> counts = new HashMap<>();

        //when
        Optional<List<Task>> nextTasksOpt = compound.getNextTasks();
        while (nextTasksOpt.isPresent() && cnt < maxCnt) {
            List<Task> nextTasks = nextTasksOpt.get();
            cnt += nextTasks.size();
            nextTasks.forEach(task -> {
                task.getHist().getRecords().add(makeHistRec());
                counts.computeIfAbsent(((TestTask) task).getContent(), _ -> new AtomicInteger(0)).incrementAndGet();
            });
            nextTasksOpt = compound.getNextTasks();
        }

        //then
        assertCnt(maxCnt, 0.1, counts.get("1").get());
        assertCnt(maxCnt, 0.3, counts.get("2").get());
        assertCnt(maxCnt, 0.6, counts.get("3").get());
    }

    @Test
    void getNextTasks_returns_a_task_while_any_strategy_has_tasks() {
        for (int i = 0; i < 100; i++) {
            //given
            RepeatStrategy str1 = new RepeatStrategyCircle(
                utils, makeTasks(1, "1"), Instant.MIN, 0.3, Optional.of(1)
            );
            RepeatStrategy str2 = new RepeatStrategyCircle(
                utils, makeTasks(10, "2"), Instant.MIN, 0.3, Optional.of(1)
            );
            RepeatStrategyCompound compound = new RepeatStrategyCompound(List.of(
                Pair.of(90, str1), Pair.of(10, str2)
            ));

            //when, then
            assertReturnsTasksThenCompletes(compound, 11);
        }
    }

    @Test
    void getNextTasks_ignores_strategies_with_zero_share() {
        //given
        RepeatStrategy str1 = new RepeatStrategyCircle(
            utils, makeTasks(5, "1"), Instant.MIN, 0.3, Optional.empty()
        );
        RepeatStrategy str2 = new RepeatStrategyCircle(
            utils, makeTasks(3, "2"), Instant.MIN, 0.3, Optional.of(1)
        );
        RepeatStrategyCompound compound = new RepeatStrategyCompound(List.of(
            Pair.of(0, str1), Pair.of(1, str2)
        ));

        //when, then
        assertReturnsTasksThenCompletes(compound, 3);
    }

    @Test
    void getNextTasks_returns_empty_list_if_there_are_no_active_tasks_but_exercise_is_not_completed() {
        //given
        RepeatStrategy waiting = Mockito.mock(RepeatStrategy.class);
        Mockito.when(waiting.getNextTasks()).thenReturn(Optional.of(List.of()));
        RepeatStrategy str2 = new RepeatStrategyCircle(
            utils, makeTasks(1, "2"), Instant.MIN, 0.3, Optional.of(1)
        );
        RepeatStrategyCompound compound = new RepeatStrategyCompound(List.of(
            Pair.of(1, waiting), Pair.of(1, str2)
        ));

        //when, then
        assertReturnsTask(compound);
        Assertions.assertEquals(Optional.of(List.of()), compound.getNextTasks());

        //when a waiting task becomes active
        Task task = makeTask("1");
        Mockito.when(waiting.getNextTasks()).thenReturn(Optional.of(List.of(task)));

        //then
        Assertions.assertEquals(Optional.of(List.of(task)), compound.getNextTasks());
    }

    private void assertReturnsTasksThenCompletes(RepeatStrategy strategy, int expectedCnt) {
        for (int i = 0; i < expectedCnt; i++) {
            assertReturnsTask(strategy);
        }
        Assertions.assertEquals(Optional.empty(), strategy.getNextTasks());
    }

    private void assertReturnsTask(RepeatStrategy strategy) {
        List<Task> tasks = strategy.getNextTasks().orElseThrow();
        Assertions.assertEquals(1, tasks.size());
        tasks.getFirst().getHist().getRecords().add(makeHistRec());
    }

    private void assertCnt(int maxCnt, double pct, int actualCnt) {
        double expCnt = maxCnt * pct;
        double minExpCnt = expCnt * 0.9;
        double maxExpCnt = expCnt * 1.1;
        Assertions.assertTrue(minExpCnt <= actualCnt);
        Assertions.assertTrue(actualCnt <= maxExpCnt);
    }

    private List<Task> makeTasks(int count, String content) {
        return Stream.generate(() -> content).limit(count).map(_ -> makeTask(content)).toList();
    }

    private Task makeTask(String content) {
        return new TestTask(content);
    }

    private HistRec makeHistRec() {
        return new TestHistRec(Instant.now(), BigDecimal.ONE);
    }

    @RequiredArgsConstructor
    private static class TestHist implements Hist {
        private final List<HistRec> hist;

        @Override
        public List<HistRec> getRecords() {
            return hist;
        }

        @Override
        public int getBucketIdx(int maxBucketIdx) {
            return 0;
        }
    }

    private static class TestTask implements Task, HasBaseTask {
        private final Hist hist = new TestHist(new ArrayList<>());
        @Getter
        private final String content;

        private TestTask(String content) {
            this.content = content;
        }

        @Override
        public Hist getHist() {
            return hist;
        }

        @Override
        public String getDir() {
            return "";
        }

        @Override
        public RepeatStrategyType getSelectedByStrategyType() {
            return RepeatStrategyType.CIRCLE;
        }

        @Override
        public org.igye.remem3.app.dto.Task getBaseTask() {
            return new org.igye.remem3.app.dto.Task(
                Card.Translate.builder().file(Optional.empty()).build(),
                new TaskType.Translate("", "")
            );
        }
    }

    @RequiredArgsConstructor
    @Getter
    private static class TestHistRec implements HistRec {
        private final Instant time;
        private final BigDecimal mark;
    }
}