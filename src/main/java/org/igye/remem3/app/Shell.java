package org.igye.remem3.app;

import org.apache.commons.lang3.tuple.Pair;
import org.devtoolsgroup.simplespelshell.FileSystemAwareSpelShell;
import org.igye.remem3.app.controllers.beans.dto.CardFilter;
import org.igye.remem3.app.controllers.beans.dto.ExerciseDef;
import org.igye.remem3.app.controllers.beans.dto.RepeatStrategyParams;
import org.igye.remem3.app.controllers.beans.dto.TaskFilter;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

public interface Shell extends FileSystemAwareSpelShell {

    Shell shell();

    HashMap<?, ?> hashMap(Map<?, ?> map);

    Object parseJson(String jsonStr);

    String toJson(Object obj);

    List<Pair<String, Object>> getBeans();

    <T> List<Pair<String, T>> getBeans(Class<T> type);

    <T> Pair<String, T> getBean(Class<T> type);

    CardUtils cardUtils();

    TaskFilter taskFilter(TaskFilter taskFilter);

    CardFilter cardFilter(String initScript, String processElemScript);

    Instant instant(Instant instant);

    <T> Supplier<T> supplier(T obj);

    RepeatStrategyParams.RepeatStrategyBucketsParams.RepeatStrategyBucketsParamsBuilder repeatStrategyBuckets();

    RepeatStrategyParams.RepeatStrategyCircleParams.RepeatStrategyCircleParamsBuilder repeatStrategyCircle();

    RepeatStrategyParams.RepeatStrategyRetryFailedParams.RepeatStrategyRetryFailedParamsBuilder repeatStrategyRetryFailed();

    RepeatStrategyParams.RepeatStrategyQueueParams.RepeatStrategyQueueParamsBuilder repeatStrategyQueue();

    ExerciseDef.SimpleExerciseDef.SimpleExerciseDefBuilder exercise(String name);

    ExerciseDef.CompoundExerciseDef.CompoundExerciseDefBuilder compoundExercise();
}
