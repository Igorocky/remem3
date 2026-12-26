package org.igye.remem3.app.repeatstrategy.impl;

import org.apache.commons.lang3.tuple.Pair;
import org.igye.remem3.app.repeatstrategy.RepeatStrategy;
import org.igye.remem3.app.repeatstrategy.Task;
import org.igye.remem3.html.HtmlBuilder;
import org.igye.remem3.html.HtmlElem;
import org.igye.remem3.utils.Exn;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

public class RepeatStrategyCompound extends HtmlBuilder implements RepeatStrategy {
    private final List<RepeatStrategy> childStrategies;
    private final List<Integer> sharesInt;
    private final ArrayList<Optional<ArrayList<Task>>> selectedTasks;
    private final Random rnd;
    private final boolean hasDailyUniqueCount;
    private Optional<Integer> lastStrategyIdx = Optional.empty();

    public RepeatStrategyCompound(List<Pair<Integer, RepeatStrategy>> strategies) {
        this.childStrategies = strategies.stream().map(Pair::getRight).toList();
        this.sharesInt = strategies.stream().map(Pair::getLeft).toList();
        sharesInt.forEach(share -> {
            if (share < 0) {
                throw new Exn("Shares must be non-negative, but got %s.".formatted(share));
            }
        });
        if (sharesInt.stream().reduce(0, Integer::sum) < 1) {
            throw new Exn("At least one share must be positive");
        }
        this.selectedTasks = childStrategies.stream()
            .map(RepeatStrategy::getNextTasks)
            .map(opt -> opt.map(ArrayList::new))
            .collect(Collectors.toCollection(ArrayList::new));
        this.rnd = new Random();
        this.hasDailyUniqueCount = childStrategies.stream().anyMatch(RepeatStrategy::hasDailyUniqueCount);
    }

    @Override
    public Optional<List<Task>> getNextTasks() {
        List<Integer> candidates = IntStream.range(0, childStrategies.size())
            .filter(this::canBeSelected)
            .boxed()
            .collect(Collectors.toCollection(ArrayList::new));
        while (!candidates.isEmpty()) {
            Integer strategyIdx = selectRandomStrategy(candidates);
            List<Task> tasks = selectedTasks.get(strategyIdx).orElseThrow(
                () -> new Exn("canBeSelected() was expected to eliminate all empty Optionals but it didn't.")
            );
            if (tasks.isEmpty()) {
                Optional<List<Task>> nextTasks = childStrategies.get(strategyIdx).getNextTasks();
                if (nextTasks.isEmpty()) {
                    selectedTasks.set(strategyIdx, Optional.empty());
                } else {
                    tasks.addAll(nextTasks.get());
                }
            }
            if (!tasks.isEmpty()) {
                lastStrategyIdx = Optional.of(strategyIdx);
                return Optional.of(List.of(tasks.removeFirst()));
            }
            candidates.remove(strategyIdx);
        }
        lastStrategyIdx = Optional.empty();
        boolean completed = IntStream.range(0, childStrategies.size()).noneMatch(this::canBeSelected);
        return completed ? Optional.empty() : Optional.of(List.of());
    }

    private boolean canBeSelected(int strategyIdx) {
        return sharesInt.get(strategyIdx) > 0 && selectedTasks.get(strategyIdx).isPresent();
    }

    private Integer selectRandomStrategy(List<Integer> candidates) {
        int rndInt = rnd.nextInt(candidates.stream().mapToInt(sharesInt::get).sum());
        for (Integer strategyIdx : candidates) {
            rndInt -= sharesInt.get(strategyIdx);
            if (rndInt < 0) {
                return strategyIdx;
            }
        }
        throw new Exn("Cannot select a strategy.");
    }

    @Override
    public HtmlElem renderLessParams(boolean historyUpdated) {
        return null;
    }

    @Override
    public HtmlElem renderMoreParams(boolean historyUpdated) {
        List<List<HtmlElem>> rows = new ArrayList<>();
        for (int i = 0; i < childStrategies.size(); i++) {
            int finalI = i;
            rows.add(List.of(
                text(sharesInt.get(i)),
                childStrategies.get(i).renderMoreParams(
                    lastStrategyIdx.map(idx -> idx == finalI && historyUpdated).orElse(false)
                )
            ));
        }
        return table(rows).attr("class", "table-single-border");
    }

    @Override
    public boolean hasDailyUniqueCount() {
        return hasDailyUniqueCount;
    }

    @Override
    public Optional<Pair<Long, Long>> getDailyUniqueCount() {
        if (!hasDailyUniqueCount) {
            return Optional.empty();
        }
        Pair<Long, Long> res = childStrategies.stream()
            .map(RepeatStrategy::getDailyUniqueCount)
            .filter(Optional::isPresent)
            .map(Optional::get)
            .reduce(Pair.of(0L, 0L), (a, b) -> Pair.of(a.getLeft() + b.getLeft(), a.getRight() + b.getRight()));
        return Optional.of(res);
    }
}
