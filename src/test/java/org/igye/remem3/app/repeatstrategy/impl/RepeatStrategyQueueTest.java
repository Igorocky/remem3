package org.igye.remem3.app.repeatstrategy.impl;

import org.igye.remem3.app.dto.Card;
import org.igye.remem3.app.dto.RepeatStrategyType;
import org.igye.remem3.app.repeatstrategy.Task;
import org.igye.remem3.utils.impl.UtilsImpl;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

class RepeatStrategyQueueTest {

    @Test
    void bucketDelays_grow_by_stepMultFactor_up_to_max_delay() {
        assertBucketDelays(List.of(0, 5, 10, 20, 40, 45), 50, 5, "2", 5);
        assertBucketDelays(List.of(0, 5, 10), 15, 5, "2", 5);
        assertBucketDelays(List.of(0, 3), 8, 5, "2", 5);
    }

    @Test
    void bucketDelays_has_single_bucket_if_all_tasks_fit_in_one_batch() {
        assertBucketDelays(List.of(0), 0, 5, "2", 5);
        assertBucketDelays(List.of(0), 5, 5, "2", 5);
    }

    @Test
    void bucketDelays_are_finite_if_stepMultFactor_is_one() {
        assertBucketDelays(List.of(0, 5, 45), 50, 5, "1", 5);
    }

    @Test
    void bucketDelays_are_calculated_from_params_adjusted_to_allowed_ranges() {
        //step 0 -> 1
        assertBucketDelays(List.of(0, 1, 2, 4, 5), 10, 0, "2", 5);
        //stepMultFactor 0.5 -> 1
        assertBucketDelays(List.of(0, 5, 45), 50, 5, "0.5", 5);
        //batchSize 0 -> 1
        assertBucketDelays(List.of(0, 5, 9), 10, 5, "2", 0);
        //batchSize 100 -> 10
        assertBucketDelays(List.of(0, 5, 10), 20, 5, "2", 100);
    }

    private void assertBucketDelays(
        List<Integer> expected, int numOfTasks, int step, String stepMultFactor, int batchSize
    ) {
        RepeatStrategyQueue strategy = Assertions.assertTimeoutPreemptively(
            Duration.ofSeconds(5),
            () -> new RepeatStrategyQueue(
                new UtilsImpl(new ObjectMapper()), makeTasks(numOfTasks), Instant.MIN,
                step, new BigDecimal(stepMultFactor), batchSize, 20
            )
        );
        Assertions.assertEquals(expected, strategy.getBucketDelays());
    }

    private List<Task> makeTasks(int count) {
        return Stream.generate(this::makeTask).limit(count).toList();
    }

    private Task makeTask() {
        Card.FillGaps card = Card.FillGaps.builder().build();
        return new TaskImpl(
            new org.igye.remem3.app.dto.Task(card, card.getTaskTypes().getFirst()),
            Instant.MIN,
            RepeatStrategyType.QUEUE
        );
    }
}
