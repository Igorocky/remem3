package org.igye.remem3.app.repeatstrategy.impl;

import org.apache.commons.lang3.tuple.Pair;
import org.igye.remem3.app.dto.Card;
import org.igye.remem3.app.dto.RepeatStrategyType;
import org.igye.remem3.app.dto.Task;
import org.igye.remem3.app.repeatstrategy.HistRec;
import org.igye.remem3.utils.Exn;
import org.igye.remem3.utils.impl.UtilsImpl;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.io.File;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static java.lang.String.format;

class RepeatStrategyBucketsTest {

    private static final BigDecimal PRECISION = new BigDecimal("0.000001");

    @Test
    void calOverdue() {
        Instant curTime = Instant.now();
        Card.FillGaps dummyCard = Card.FillGaps.builder().build();
        TaskImpl dummyTask = new TaskImpl(
            new Task(dummyCard, dummyCard.getTaskTypes().getFirst()), Instant.MIN, RepeatStrategyType.CIRCLE
        );
        RepeatStrategyBuckets strat = new RepeatStrategyBuckets(
            new UtilsImpl(new ObjectMapper()), null, 0, List.of(dummyTask), Instant.MIN,
            List.of(Duration.of(1, ChronoUnit.MINUTES))
        );
        assertEquals(
            new BigDecimal("-0.5"),
            strat.calOverdue(
                curTime, strat.durToBigDec(Duration.of(1, ChronoUnit.MINUTES)), makeHist(curTime.minusSeconds(30))
            )
        );
        assertEquals(
            new BigDecimal("0"),
            strat.calOverdue(
                curTime, strat.durToBigDec(Duration.of(1, ChronoUnit.MINUTES)), makeHist(curTime.minusSeconds(60))
            )
        );
        assertEquals(
            new BigDecimal("0"),
            strat.calOverdue(
                curTime, strat.durToBigDec(Duration.of(1, ChronoUnit.MINUTES)), List.of()
            )
        );
        assertEquals(
            new BigDecimal("0.1"),
            strat.calOverdue(
                curTime, strat.durToBigDec(Duration.of(1, ChronoUnit.MINUTES)), makeHist(curTime.minusSeconds(66))
            )
        );
        assertEquals(
            new BigDecimal("0.2"),
            strat.calOverdue(
                curTime, strat.durToBigDec(Duration.of(1, ChronoUnit.MINUTES)), makeHist(curTime.minusSeconds(72))
            )
        );
        assertEquals(
            new BigDecimal("0.5"),
            strat.calOverdue(
                curTime, strat.durToBigDec(Duration.of(1, ChronoUnit.MINUTES)), makeHist(curTime.minusSeconds(90))
            )
        );
        assertEquals(
            new BigDecimal("1"),
            strat.calOverdue(
                curTime, strat.durToBigDec(Duration.of(1, ChronoUnit.MINUTES)), makeHist(curTime.minusSeconds(120))
            )
        );
        assertEquals(
            new BigDecimal("2"),
            strat.calOverdue(
                curTime, strat.durToBigDec(Duration.of(1, ChronoUnit.MINUTES)), makeHist(curTime.minusSeconds(180))
            )
        );
    }

    @Test
    void constructor_rejects_delays_shorter_than_one_second() {
        assertDelayIsRejected(Duration.ZERO);
        assertDelayIsRejected(Duration.ofMillis(999));
        assertDelayIsRejected(Duration.ofSeconds(-1));
        Assertions.assertDoesNotThrow(() -> makeStrategy(List.of(Duration.ofSeconds(1), Duration.ofMinutes(1))));
    }

    @Test
    void getDailyUniqueCount_uses_provided_clock() {
        //given
        ZoneId zone = ZoneId.systemDefault();
        Instant startOfDay = LocalDate.of(2020, 6, 15).atStartOfDay(zone).toInstant();
        Clock clock = Clock.fixed(startOfDay.plus(12, ChronoUnit.HOURS), zone);
        List<org.igye.remem3.app.repeatstrategy.Task> tasks = List.of(
            makeTask(startOfDay.minusSeconds(1)),
            makeTask(startOfDay),
            makeTask(startOfDay.plusSeconds(1), startOfDay.plusSeconds(2)),
            makeTask()
        );

        //when
        RepeatStrategyBuckets strategy = new RepeatStrategyBuckets(
            new UtilsImpl(new ObjectMapper()), clock, 5, tasks, Instant.MIN, List.of(Duration.ofDays(2))
        );

        //then
        Assertions.assertEquals(Optional.of(Pair.of(2L, 2L)), strategy.getDailyUniqueCount());
    }

    @Test
    void getNextTasks_prefers_least_recently_used_directory_considering_inactive_tasks() {
        //given
        Instant curTime = Instant.parse("2020-06-15T12:00:00Z");
        var dir1Inactive = makeTask("dir1", curTime.minusSeconds(1));
        var dir1Active = makeTask("dir1", curTime.minus(10, ChronoUnit.DAYS));
        var dir2Active = makeTask("dir2", curTime.minus(5, ChronoUnit.DAYS));
        var dir3Inactive = makeTask("dir3", curTime.minus(1, ChronoUnit.HOURS));
        var allTasks = List.of(dir1Inactive, dir1Active, dir2Active, dir3Inactive);

        //when, then
        Assertions.assertEquals(List.of(dir2Active), getNextTasks(curTime, 1, allTasks));
        Assertions.assertEquals(Set.of(dir1Active, dir2Active), Set.copyOf(getNextTasks(curTime, 5, allTasks)));
    }

    private List<org.igye.remem3.app.repeatstrategy.Task> getNextTasks(
        Instant curTime, int batchSize, List<org.igye.remem3.app.repeatstrategy.Task> allTasks
    ) {
        return new RepeatStrategyBuckets(
            new UtilsImpl(new ObjectMapper()), Clock.fixed(curTime, ZoneId.systemDefault()), batchSize, allTasks,
            Instant.MIN, List.of(Duration.ofDays(1))
        ).getNextTasks().orElseThrow();
    }

    private org.igye.remem3.app.repeatstrategy.Task makeTask(Instant... histTimes) {
        return makeTask("dir", histTimes);
    }

    private org.igye.remem3.app.repeatstrategy.Task makeTask(String dir, Instant... histTimes) {
        String taskType = Card.FillGaps.builder().build().getTaskTypes().getFirst().getCode();
        Card.FillGaps card = Card.FillGaps.builder()
            .file(Optional.of(new File(dir, "test.fg.card")))
            .history(
                Arrays.stream(histTimes)
                    .map(time -> org.igye.remem3.app.dto.HistRec.builder()
                        .time(time)
                        .strategy(RepeatStrategyType.BUCKETS)
                        .taskType(taskType)
                        .mark(BigDecimal.ONE)
                        .build()
                    )
                    .toList()
            )
            .build();
        return new TaskImpl(
            new Task(card, card.getTaskTypes().getFirst()), Instant.MIN, RepeatStrategyType.BUCKETS
        );
    }

    private void assertDelayIsRejected(Duration delay) {
        Exn exn = Assertions.assertThrows(Exn.class, () -> makeStrategy(List.of(Duration.ofMinutes(1), delay)));
        Assertions.assertEquals(
            "Bucket delays must be at least 1 second, but got %s.".formatted(delay), exn.getMessage()
        );
    }

    private RepeatStrategyBuckets makeStrategy(List<Duration> delays) {
        return new RepeatStrategyBuckets(
            new UtilsImpl(new ObjectMapper()), null, 5, List.of(), Instant.MIN, delays
        );
    }

    private void assertEquals(BigDecimal expected, BigDecimal actual) {
        if (!(
            expected.subtract(PRECISION).compareTo(actual) <= 0
                && actual.compareTo(expected.add(PRECISION)) <= 0
        )) {
            throw new Exn(format("Expected: %s, Actual: %s", expected, actual));
        }
    }

    private List<HistRec> makeHist(Instant time) {
        return List.of(org.igye.remem3.app.dto.HistRec.builder().time(time).build());
    }

}