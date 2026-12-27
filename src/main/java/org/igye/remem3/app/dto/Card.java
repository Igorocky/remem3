package org.igye.remem3.app.dto;

import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.SuperBuilder;
import org.igye.remem3.app.dto.fillgaps.TextPart;

import java.io.File;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public sealed interface Card permits Card.BaseCard {
    Optional<File> getFile();

    BigDecimal getOrder();

    void setOrder(BigDecimal order);

    int getPriority();

    void setPriority(int priority);

    Optional<Instant> getCreatedAt();

    void setCreatedAt(Optional<Instant> createdAt);

    List<HistRec> getHistory();

    List<TaskType> getTaskTypes();

    List<Task> getTasks();

    Map<String, String> getAttrs();

    void copyFrom(Card other);

    @SuperBuilder
    @ToString(exclude = {"taskTypes", "tasks"})
    //todo: check why @EqualsAndHashCode is needed. It looks like comparing by tasks is wrong.
    @EqualsAndHashCode(exclude = {"taskTypes", "tasks"})
    sealed abstract class BaseCard implements Card permits FillGaps, Translate {
        @Getter
        @Builder.Default
        private Optional<File> file = Optional.empty();
        @Getter
        @Setter
        private BigDecimal order;
        @Getter
        @Builder.Default
        private int priority = 1;
        @Getter
        @Setter
        @Builder.Default
        private Optional<Instant> createdAt = Optional.empty();
        @Getter
        @Builder.Default
        private List<HistRec> history = List.of();
        @Getter
        @Builder.Default
        private Map<String, String> attrs = new HashMap<>();

        private List<TaskType> taskTypes;
        private List<Task> tasks;

        abstract protected void childCopyFrom(Card other);

        abstract protected List<TaskType> makeTaskTypes();

        @Override
        public void copyFrom(Card other) {
            file = other.getFile();
            order = other.getOrder();
            priority = other.getPriority();
            createdAt = other.getCreatedAt();
            history = new ArrayList<>(other.getHistory());
            attrs = new HashMap<>(other.getAttrs());
            taskTypes = null;
            tasks = null;
            childCopyFrom(other);
        }

        @Override
        public List<TaskType> getTaskTypes() {
            if (taskTypes == null) {
                taskTypes = makeTaskTypes();
            }
            return taskTypes;
        }

        @Override
        public List<Task> getTasks() {
            if (tasks == null) {
                tasks = getTaskTypes().stream()
                    .map(taskType -> new Task(this, taskType))
                    .toList();
            }
            return tasks;
        }

        @Override
        public void setPriority(int priority) {
            this.priority = Math.clamp(priority, 0, 3);
        }
    }

    @SuperBuilder
    @ToString(callSuper = true)
    @EqualsAndHashCode(callSuper = true)
    final class FillGaps extends BaseCard {
        @Getter
        @Builder.Default
        private String lang = "";
        @Getter
        @Builder.Default
        private String descr = "";
        @Getter
        @Setter
        @Builder.Default
        private List<TextPart> text = List.of();
        @Getter
        @Setter
        @Builder.Default
        private String notes = "";

        @Override
        protected void childCopyFrom(Card card) {
            FillGaps other = (FillGaps) card;
            lang = other.getLang();
            descr = other.getDescr();
            text = other.getText();
            notes = other.getNotes();
        }

        @Override
        protected List<TaskType> makeTaskTypes() {
            return List.of(new TaskType.FillGaps(lang));
        }
    }

    @SuperBuilder
    @ToString(callSuper = true)
    @EqualsAndHashCode(callSuper = true)
    final class Translate extends BaseCard {
        @Getter
        @Builder.Default
        private String lang1 = "";
        @Getter
        @Setter
        @Builder.Default
        private String text1 = "";
        @Getter
        @Setter
        @Builder.Default
        private OutputFormat text1OutputFormat = OutputFormat.PLAIN_TEXT;
        @Getter
        @Setter
        @Builder.Default
        private boolean exactMatch1 = false;
        @Getter
        @Setter
        @Builder.Default
        private String example1 = "";
        @Getter
        @Builder.Default
        private String lang2 = "";
        @Getter
        @Setter
        @Builder.Default
        private String text2 = "";
        @Getter
        @Setter
        @Builder.Default
        private OutputFormat text2OutputFormat = OutputFormat.PLAIN_TEXT;
        @Getter
        @Setter
        @Builder.Default
        private boolean exactMatch2 = false;
        @Getter
        @Setter
        @Builder.Default
        private String example2 = "";
        @Getter
        @Setter
        @Builder.Default
        private String notes = "";

        @Override
        protected void childCopyFrom(Card card) {
            Translate other = (Translate) card;
            lang1 = other.getLang1();
            text1 = other.getText1();
            text1OutputFormat = other.getText1OutputFormat();
            exactMatch1 = other.isExactMatch1();
            example1 = other.getExample1();
            lang2 = other.getLang2();
            text2 = other.getText2();
            text2OutputFormat = other.getText2OutputFormat();
            exactMatch2 = other.isExactMatch2();
            example2 = other.getExample2();
            notes = other.getNotes();
        }

        @Override
        protected List<TaskType> makeTaskTypes() {
            return List.of(
                new TaskType.Translate(lang1, lang2),
                new TaskType.Translate(lang2, lang1)
            );
        }
    }

}
