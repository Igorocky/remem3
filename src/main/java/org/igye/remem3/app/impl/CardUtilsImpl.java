package org.igye.remem3.app.impl;

import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.collections4.ListUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.Pair;
import org.igye.remem3.app.CardUtils;
import org.igye.remem3.app.Settings;
import org.igye.remem3.app.controllers.newcard.CardDto;
import org.igye.remem3.app.dto.Card;
import org.igye.remem3.app.dto.HistRec;
import org.igye.remem3.app.dto.OutputFormat;
import org.igye.remem3.app.dto.RepeatStrategyType;
import org.igye.remem3.app.dto.fillgaps.TextPart;
import org.igye.remem3.app.imprt.CardCollectionDto;
import org.igye.remem3.app.imprt.ChapterDto;
import org.igye.remem3.app.imprt.QuestionAnswerCardDto;
import org.igye.remem3.app.imprt.TranslationCardDto;
import org.igye.remem3.html.HtmlParser;
import org.igye.remem3.utils.Exn;
import org.igye.remem3.utils.Func;
import org.igye.remem3.utils.Utils;

import java.io.File;
import java.io.FileWriter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static java.lang.String.format;
import static org.igye.remem3.app.controllers.convertfillgapstotrnaslate.ConvertFillGapsToTranslateRenderer.ATTR_AUTO_GENERATED_FROM;

@RequiredArgsConstructor
public class CardUtilsImpl implements CardUtils {
    private static final Pattern GAP_PATTERN = Pattern.compile("\\[\\[([^\\[\\]]*)\\]\\]");
    private static final Pattern HIST_PATTERN = Pattern.compile(
        "^(\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z)\\s+(\\S+)\\s+(\\S+)\\s+(\\d+(\\.\\d+)?)(\\s+(.*))?$"
    );
    private static final Pattern TRANSLATE_TEXT_KEY_PATTERN = Pattern.compile(
        "(###text[12])(?:\\s+([^:]+)\\s+([=~]))?(?:\\s+:(\\S+))?"
    );
    private static final String ATTR_LANG = "###lang";
    protected static final String ATTR_LANG_1 = "###lang1";
    protected static final String ATTR_LANG_2 = "###lang2";
    protected static final String ATTR_EXACT_MATCH_1 = "###exact_match1";
    protected static final String ATTR_EXACT_MATCH_2 = "###exact_match2";
    protected static final String ATTR_TEXT_1_FORMAT = "###text1_format";
    protected static final String ATTR_TEXT_2_FORMAT = "###text2_format";
    private static final String ATTR_DESCR = "###descr";
    private static final String ATTR_TEXT = "###text";
    protected static final String ATTR_TEXT_1 = "###text1";
    protected static final String ATTR_TEXT_2 = "###text2";
    private static final String ATTR_EXAMPLE_1 = "###example1";
    private static final String ATTR_EXAMPLE_2 = "###example2";
    private static final String ATTR_NOTES = "###notes";
    private static final String ATTR_HIST = "###hist";
    private static final String ATTR_ORDER = "###order";
    private static final String ATTR_PRIORITY = "###priority";
    private static final String ATTR_CREATED_AT = "###created_at";
    private static final String ATTR_PREFIX = "###attr__";
    public static final String ATTR_GENERATED_BY = "generatedBy";
    public static final String CARD_EXTENSION = ".card";
    public static final String CARD_FILL_GAPS_FILE_EXTENSION = ".fg" + CARD_EXTENSION;
    public static final String CARD_TRANSLATE_FILE_EXTENSION = ".tr" + CARD_EXTENSION;
    public static final DateTimeFormatter HIST_TIME_FORMATTER = DateTimeFormatter.ofPattern(
        "yyyy-MM-dd'T'HH:mm:ss'Z'"
    );

    private final Utils utils;
    private final Settings settings;
    private final HtmlParser htmlParser = new HtmlParser();

    @Override
    public Card loadCard(File file) {
        try {
            return parseCard(utils.readStringFromFile(file), file);
        } catch (Exception ex) {
            throw new Exn(
                format(
                    "An exception occurred while reading a card from the file %s: %s",
                    file.getAbsolutePath(),
                    ex.getMessage()
                ),
                ex
            );
        }
    }

    @Override
    public Card parseCard(String str, File file) {
        if (file.getName().endsWith(CARD_FILL_GAPS_FILE_EXTENSION)) {
            return parseFillGapsCard(str, Optional.of(file));
        } else if (file.getName().endsWith(CARD_TRANSLATE_FILE_EXTENSION)) {
            return parseTranslateCard(str, Optional.of(file));
        }
        throw new Exn("Unsupported type of card " + file.getAbsolutePath());
    }

    @Override
    public String cardToString(Card card) {
        return switch (card) {
            case Card.FillGaps c -> fillGapsCardToString(c);
            case Card.Translate c -> translateCardToString(c);
        };
    }

    @SneakyThrows
    @Override
    public List<Card> loadAllCards(File dir) {
        return loadCards(dir, Files::walk);
    }

    @Override
    public List<Card> loadCardsNonRec(File dir) {
        return loadCards(dir, Files::list);
    }

    @Override
    public void saveCard(File file, Card card) {
        try {
            List<String> errors = validateCard(card);
            if (!errors.isEmpty()) {
                throw new Exn("The card has errors:\n" + String.join(";\n", errors));
            }
            File dir = file.getParentFile();
            dir.mkdirs();
            if (card.getOrder() == null) {
                card.setOrder(getOrderForNewCard(dir));
            }
            utils.writeStringToFile(cardToString(card), file);
        } catch (Exception ex) {
            throw new Exn(
                format(
                    "An exception occurred while writing a card to the file %s: %s",
                    file.getAbsolutePath(),
                    ex.getMessage()
                ),
                ex
            );
        }
    }

    @Override
    public void saveCard(Card card) {
        if (card.getFile().isEmpty()) {
            throw new Exn("Cannot save card because it doesn't have a file.");
        }
        saveCard(card.getFile().get(), card);
    }

    @Override
    public List<String> validateCard(Card card) {
        List<String> errors = switch (card) {
            case Card.FillGaps c -> validateFillGapsCard(c);
            case Card.Translate c -> validateTranslateCard(c);
        };
        card.getFile().map(File::getParentFile).ifPresent(dir -> getReferencedCards(card).forEach(refCardName -> {
            File refCardFile = new File(dir, refCardName);
            if (!refCardFile.exists()) {
                errors.add("A referenced card %s doesn't exist.".formatted(refCardName));
            }
        }));
        return errors;
    }

    @Override
    public List<String> getReferencedCards(Card card) {
        return switch (card) {
            case Card.FillGaps _ -> List.of();
            case Card.Translate c -> {
                String generatedFrom = c.getAttrs().get(ATTR_AUTO_GENERATED_FROM);
                if (generatedFrom != null) {
                    yield List.of(generatedFrom.substring(0, Math.max(generatedFrom.indexOf(":"), 0)));
                } else {
                    yield List.of();
                }
            }
        };
    }

    @SneakyThrows
    @Override
    public void appendHistRecToFile(File file, HistRec histRec) {
        try (FileWriter wr = new FileWriter(file, true)) {
            wr.append("\n").append(histRecToStr(histRec));
        }
    }

    @Override
    public Card makeCard(CardDto cardDto) {
        return switch (cardDto) {
            case CardDto.FillGaps dto -> Card.FillGaps.builder()
                .createdAt(Optional.of(Instant.now()))
                .lang(dto.getLang())
                .text(parseText(dto.getText()))
                .notes(dto.getNotes())
                .history(List.of())
                .attrs(dto.getAttrs())
                .build();
            case CardDto.Translate dto -> Card.Translate.builder()
                .createdAt(Optional.of(Instant.now()))
                .lang1(dto.getLang1())
                .text1(dto.getText1())
                .text1OutputFormat(dto.getText1OutputFormat())
                .exactMatch1(dto.isExactMatch1())
                .example1(dto.getExample1())
                .lang2(dto.getLang2())
                .text2(dto.getText2())
                .text2OutputFormat(dto.getText2OutputFormat())
                .exactMatch2(dto.isExactMatch2())
                .example2(dto.getExample2())
                .notes(dto.getNotes())
                .history(List.of())
                .attrs(dto.getAttrs())
                .build();
        };
    }

    @Override
    public String makeFileNameForCard(Card card) {
        return makeFileNameForCard(switch (card) {
            case Card.FillGaps _ -> CARD_FILL_GAPS_FILE_EXTENSION;
            case Card.Translate _ -> CARD_TRANSLATE_FILE_EXTENSION;
        });
    }

    @Override
    public List<TextPart> parseText(String str) {
        if (StringUtils.isBlank(str)) {
            return Collections.emptyList();
        }
        Matcher matcher = GAP_PATTERN.matcher(str);
        int lastIdx = 0;
        ArrayList<TextPart> res = new ArrayList<>();
        while (matcher.find()) {
            if (lastIdx < matcher.start()) {
                res.add(TextPart.Text.builder().text(str.substring(lastIdx, matcher.start()).trim()).build());
            }
            String gapText = matcher.group(1);
            String[] gapParts = gapText.split("\\|");
            if (gapParts.length > 3) {
                throw new Exn(format("gapParts.length > 3 for %s", gapText));
            }
            res.add(
                TextPart.Gap.builder()
                    .answer(getElemOrEmptyStr(gapParts, 0))
                    .hint(getElemOrEmptyStr(gapParts, 1))
                    .notes(getElemOrEmptyStr(gapParts, 2))
                    .build()
            );
            lastIdx = matcher.end();
        }
        if (lastIdx < str.length()) {
            res.add(TextPart.Text.builder().text(str.substring(lastIdx).trim()).build());
        }
        return res;
    }

    @Override
    public String textToString(List<TextPart> text) {
        StringBuilder sb = new StringBuilder();
        appendText(sb, text);
        return sb.toString();
    }

    @Override
    public List<String> validateCardsForImport(File baseDir, CardCollectionDto cards, boolean skipRootDir) {
        return prepareCardsForImport(baseDir, cards, skipRootDir, new ArrayList<>(), new ArrayList<>());
    }

    @Override
    public List<String> importCards(File baseDir, CardCollectionDto cards, boolean skipRootDir) {
        List<Pair<File, String>> dirsToCreate = new ArrayList<>();
        List<Card> cardsToSave = new ArrayList<>();
        List<String> errors = prepareCardsForImport(baseDir, cards, skipRootDir, dirsToCreate, cardsToSave);
        if (!errors.isEmpty()) {
            return errors;
        }
        dirsToCreate.forEach(parentDirAndName -> {
            File parentDir = parentDirAndName.getLeft();
            String dirName = parentDirAndName.getRight();
            if (!new File(parentDir, dirName).isDirectory()) {
                utils.createNewDir(parentDir, dirName);
            }
        });
        cardsToSave.forEach(this::saveCard);
        return List.of();
    }

    private List<String> prepareCardsForImport(
        File baseDir,
        CardCollectionDto cards,
        boolean skipRootDir,
        List<Pair<File, String>> dirsToCreate,
        List<Card> cardsToSave
    ) {
        ChapterDto rootChapter = cards.getCards();
        if (rootChapter == null) {
            return List.of("The card collection doesn't have the root chapter.");
        }
        List<String> errors = new ArrayList<>();
        Map<String, String> attrs = StringUtils.isBlank(cards.getGeneratedBy())
            ? Map.of()
            : Map.of(ATTR_GENERATED_BY, cards.getGeneratedBy().trim());
        if (skipRootDir) {
            prepareChapterContentForImport(
                baseDir, "/" + rootChapter.getChapterName(), rootChapter, attrs, dirsToCreate, cardsToSave, errors
            );
        } else {
            prepareChapterForImport(baseDir, "", rootChapter, attrs, dirsToCreate, cardsToSave, errors);
        }
        return errors;
    }

    private void prepareChapterForImport(
        File parentDir,
        String parentPath,
        ChapterDto chapter,
        Map<String, String> attrs,
        List<Pair<File, String>> dirsToCreate,
        List<Card> cardsToSave,
        List<String> errors
    ) {
        String chapterPath = parentPath + "/" + chapter.getChapterName();
        String dirName;
        try {
            dirName = utils.sanitizeDirName(chapter.getChapterName());
        } catch (Exn ex) {
            errors.add("Chapter %s: %s".formatted(chapterPath, ex.getMessage()));
            return;
        }
        File dir = new File(parentDir, dirName);
        if (dir.exists() && !dir.isDirectory()) {
            errors.add("Chapter %s: '%s' already exists and it is not a directory.".formatted(chapterPath, dir));
            return;
        }
        dirsToCreate.add(Pair.of(parentDir, dirName));
        prepareChapterContentForImport(dir, chapterPath, chapter, attrs, dirsToCreate, cardsToSave, errors);
    }

    private void prepareChapterContentForImport(
        File dir,
        String chapterPath,
        ChapterDto chapter,
        Map<String, String> attrs,
        List<Pair<File, String>> dirsToCreate,
        List<Card> cardsToSave,
        List<String> errors
    ) {
        List<org.igye.remem3.app.imprt.CardDto> cardDtos = ListUtils.emptyIfNull(chapter.getCards());
        for (int i = 0; i < cardDtos.size(); i++) {
            String cardPath = "Chapter %s, card #%s: ".formatted(chapterPath, i + 1);
            Card card;
            try {
                card = switch (cardDtos.get(i)) {
                    case QuestionAnswerCardDto dto -> makeCardForImport(dir, dto, attrs);
                    case TranslationCardDto dto -> makeCardForImport(dir, dto, attrs);
                    case null, default -> throw new Exn("Unsupported type of card.");
                };
            } catch (Exn ex) {
                errors.add(cardPath + ex.getMessage());
                continue;
            }
            List<String> cardErrors = validateCard(card);
            cardErrors.forEach(error -> errors.add(cardPath + error));
            if (cardErrors.isEmpty()) {
                cardsToSave.add(card);
            }
        }
        for (ChapterDto subChapter : ListUtils.emptyIfNull(chapter.getChapters())) {
            if (subChapter == null) {
                errors.add("Chapter %s: A sub-chapter cannot be null.".formatted(chapterPath));
            } else {
                prepareChapterForImport(dir, chapterPath, subChapter, attrs, dirsToCreate, cardsToSave, errors);
            }
        }
    }

    private Card makeCardForImport(File dir, QuestionAnswerCardDto dto, Map<String, String> attrs) {
        if (StringUtils.isBlank(settings.getQuestionLanguage()) || StringUtils.isBlank(settings.getAnswerLanguage())) {
            throw new Exn(
                "The question language and the answer language must be set in the settings"
                    + " to import question-answer cards."
            );
        }
        return Card.Translate.builder()
            .file(Optional.of(new File(dir, makeFileNameForCard(CARD_TRANSLATE_FILE_EXTENSION))))
            .createdAt(Optional.of(Instant.now()))
            .lang1(settings.getQuestionLanguage())
            .text1(StringUtils.defaultString(dto.getQuestion()).trim())
            .exactMatch1(false)
            .lang2(settings.getAnswerLanguage())
            .text2(StringUtils.defaultString(dto.getAnswer()).trim())
            .exactMatch2(false)
            .notes(StringUtils.defaultString(dto.getNotes()).trim())
            .attrs(new HashMap<>(attrs))
            .build();
    }

    private Card makeCardForImport(File dir, TranslationCardDto dto, Map<String, String> attrs) {
        return Card.Translate.builder()
            .file(Optional.of(new File(dir, makeFileNameForCard(CARD_TRANSLATE_FILE_EXTENSION))))
            .createdAt(Optional.of(Instant.now()))
            .lang1(StringUtils.defaultString(dto.getFromLanguage()).trim())
            .text1(StringUtils.defaultString(dto.getTextToTranslate()).trim())
            .exactMatch1(false)
            .lang2(StringUtils.defaultString(dto.getToLanguage()).trim())
            .text2(StringUtils.defaultString(dto.getTranslatedText()).trim())
            .exactMatch2(false)
            .notes(StringUtils.defaultString(dto.getNotes()).trim())
            .attrs(new HashMap<>(attrs))
            .build();
    }

    private String makeFileNameForCard(String extension) {
        return UUID.randomUUID().toString().replace("-", "_") + extension;
    }

    private List<String> validateFillGapsCard(Card.FillGaps card) {
        ArrayList<String> res = new ArrayList<>();
        String lang = card.getLang();
        if (StringUtils.isBlank(lang)) {
            res.add("Language is not set.");
        } else if (!settings.getLanguages().contains(lang)) {
            res.add(format("Language '%s' is not registered.", lang));
        }
        List<TextPart> text = card.getText();
        if (CollectionUtils.isEmpty(text)) {
            res.add("Text is empty.");
        } else {
            StringBuilder sb = new StringBuilder();
            appendText(sb, text);
            if (StringUtils.isBlank(sb.toString())) {
                res.add("Text is empty.");
            } else {
                long numOfGaps = text.stream()
                    .filter(part -> part instanceof TextPart.Gap)
                    .count();
                if (numOfGaps == 0) {
                    res.add("At least one gap must be defined.");
                } else {
                    res.addAll(
                        text.stream()
                            .filter(part -> part instanceof TextPart.Gap gap && StringUtils.isBlank((gap).getAnswer()))
                            .map(_ -> "A gap cannot be empty.")
                            .toList()
                    );
                }
            }
        }
        return res;
    }

    private List<String> validateTranslateCard(Card.Translate card) {
        ArrayList<String> res = new ArrayList<>();
        String lang1 = card.getLang1();
        if (StringUtils.isBlank(lang1)) {
            res.add("Language1 is not set.");
        } else if (!settings.getLanguages().contains(lang1)) {
            res.add(format("Language1 '%s' is not registered.", lang1));
        }
        String text1 = card.getText1();
        if (StringUtils.isBlank(text1)) {
            res.add("Text1 is not set.");
        } else {
            validateOutputFormat("Text1", text1, card.getText1OutputFormat()).ifPresent(res::add);
        }
        if (card.isExactMatch1() && card.getText1OutputFormat() != OutputFormat.PLAIN_TEXT) {
            res.add("Text1: Exact match (=) can be used with the text format only.");
        }
        String lang2 = card.getLang2();
        if (StringUtils.isBlank(lang2)) {
            res.add("Language2 is not set.");
        } else if (!settings.getLanguages().contains(lang2)) {
            res.add(format("Language2 '%s' is not registered.", lang2));
        }
        String text2 = card.getText2();
        if (StringUtils.isBlank(text2)) {
            res.add("Text2 is not set.");
        } else {
            validateOutputFormat("Text2", text2, card.getText2OutputFormat()).ifPresent(res::add);
        }
        if (card.isExactMatch2() && card.getText2OutputFormat() != OutputFormat.PLAIN_TEXT) {
            res.add("Text2: Exact match (=) can be used with the text format only.");
        }
        if (lang1.equals(lang2)) {
            res.add("Languages must be different.");
            //otherwise we will have two identical tasks pointing to the same card and this will cause problems
            //in repeat strategies
        }
        return res;
    }

    private Optional<String> validateOutputFormat(String propName, String text, OutputFormat format) {
        return switch (format) {
            case PLAIN_TEXT -> Optional.empty();
            case HTML -> {
                try {
                    htmlParser.parse(text);
                    yield Optional.empty();
                } catch (Exn ex) {
                    yield Optional.of("%s: %s".formatted(propName, ex.getMessage()));
                }
            }
        };
    }

    protected String fillGapsCardToString(Card.FillGaps card) {
        StringBuilder sb = new StringBuilder();
        sb.append(ATTR_LANG).append("\n").append(card.getLang());
        sb.append("\n\n").append(ATTR_DESCR).append("\n").append(nullToEmptyStr(card.getDescr()));
        sb.append("\n\n").append(ATTR_TEXT).append("\n");
        appendText(sb, card.getText());
        sb.append("\n\n").append(ATTR_NOTES).append("\n").append(nullToEmptyStr(card.getNotes()));
        saveAttrs(sb, card.getAttrs());
        appendOrderPriorityCreatedAtAndHist(
            sb, card.getOrder(), card.getPriority(), card.getCreatedAt(), card.getHistory()
        );
        return sb.toString();
    }

    protected String translateCardToString(Card.Translate card) {
        StringBuilder sb = new StringBuilder();
        sb.append(ATTR_TEXT_1).append(" ").append(card.getLang1()).append(" ").append(card.isExactMatch1() ? "=" : "~");
        appendOutputFormat(sb, card.getText1OutputFormat());
        sb.append("\n").append(card.getText1());
        sb.append("\n\n").append(ATTR_TEXT_2).append(" ").append(card.getLang2()).append(" ").append(card.isExactMatch2() ? "=" : "~");
        appendOutputFormat(sb, card.getText2OutputFormat());
        sb.append("\n").append(card.getText2());

        sb.append("\n\n").append(ATTR_EXAMPLE_1).append("\n").append(nullToEmptyStr(card.getExample1()));
        sb.append("\n\n").append(ATTR_EXAMPLE_2).append("\n").append(nullToEmptyStr(card.getExample2()));
        sb.append("\n\n").append(ATTR_NOTES).append("\n").append(nullToEmptyStr(card.getNotes()));
        saveAttrs(sb, card.getAttrs());
        appendOrderPriorityCreatedAtAndHist(
            sb, card.getOrder(), card.getPriority(), card.getCreatedAt(), card.getHistory()
        );
        return sb.toString();
    }

    private void appendOutputFormat(StringBuilder sb, OutputFormat format) {
        if (format != OutputFormat.PLAIN_TEXT) {
            sb.append(" :").append(format.getShortName());
        }
    }

    private void saveAttrs(StringBuilder sb, Map<String, String> attrs) {
        attrs.entrySet().stream()
            .sorted(Map.Entry.comparingByKey())
            .forEach(e -> sb.append("\n\n").append(ATTR_PREFIX).append(e.getKey()).append("\n").append(e.getValue()));
    }

    private void appendOrderPriorityCreatedAtAndHist(
        StringBuilder sb,
        BigDecimal order,
        int priority,
        Optional<Instant> createdAt,
        List<HistRec> hist
    ) {
        if (order != null) {
            sb.append("\n\n").append(ATTR_ORDER).append("\n").append(order);
        }
        sb.append("\n\n").append(ATTR_PRIORITY).append("\n").append(priority);
        sb.append("\n\n").append(ATTR_CREATED_AT).append("\n").append(
            createdAt.map(this::instantToStr).orElse("")
        );
        sb.append("\n\n").append(ATTR_HIST);
        appendHistory(sb, hist);
    }

    private void appendText(StringBuilder sb, List<TextPart> text) {
        if (CollectionUtils.isEmpty(text)) {
            return;
        }
        sb.append(textPartToStr(text.getFirst()));
        for (int i = 1; i < text.size(); i++) {
            sb.append(" ").append(textPartToStr(text.get(i)));
        }
    }

    private String textPartToStr(TextPart textPart) {
        return switch (textPart) {
            case TextPart.Text text -> text.getText();
            case TextPart.Gap gap -> {
                StringBuilder sb = new StringBuilder("[[").append(gap.getAnswer());
                String hint = gap.getHint();
                boolean hintAdded = false;
                if (StringUtils.isNotBlank(hint)) {
                    sb.append("|").append(hint);
                    hintAdded = true;
                }
                String notes = gap.getNotes();
                if (StringUtils.isNotBlank(notes)) {
                    if (!hintAdded) {
                        sb.append("|");
                    }
                    sb.append("|").append(notes);
                }
                sb.append("]]");
                yield sb.toString();
            }
        };
    }

    private void appendHistory(StringBuilder sb, List<HistRec> history) {
        history.forEach(histRec -> sb.append("\n").append(histRecToStr(histRec)));
    }

    private String instantToStr(Instant inst) {
        return HIST_TIME_FORMATTER.format(inst.atOffset(ZoneOffset.UTC));
    }

    protected String histRecToStr(HistRec histRec) {
        StringBuilder sb = new StringBuilder();
        sb.append(instantToStr(histRec.getTime()))
            .append(" ").append(histRec.getStrategy())
            .append(" ").append(histRec.getTaskType())
            .append(" ").append(histRec.getMark())
            .append(" ").append(histRec.getNotes().replace("\n", "\\n").replace("\r", "\\r"));
        return sb.toString();
    }

    protected Card parseTranslateCard(String str, Optional<File> file) {
        Map<String, List<String>> props = parseProps(str);
        return Card.Translate.builder()
            .file(file)
            .order(getBigDecimal(props, ATTR_ORDER, null))
            .priority(getInt(props, ATTR_PRIORITY, 1))
            .createdAt(getInstantOpt(props, ATTR_CREATED_AT))
            .lang1(getStr(props, ATTR_LANG_1, "").trim())
            .text1(getStr(props, ATTR_TEXT_1, "").trim())
            .text1OutputFormat(getOutputFormat(props, ATTR_TEXT_1_FORMAT))
            .exactMatch1(getBool(props, ATTR_EXACT_MATCH_1, false))
            .example1(getStr(props, ATTR_EXAMPLE_1, "").trim())
            .lang2(getStr(props, ATTR_LANG_2, "").trim())
            .text2(getStr(props, ATTR_TEXT_2, "").trim())
            .text2OutputFormat(getOutputFormat(props, ATTR_TEXT_2_FORMAT))
            .exactMatch2(getBool(props, ATTR_EXACT_MATCH_2, false))
            .example2(getStr(props, ATTR_EXAMPLE_2, "").trim())
            .notes(getStr(props, ATTR_NOTES, "").trim())
            .history(parseHistory(props.computeIfAbsent(ATTR_HIST, _ -> List.of())))
            .attrs(extractAttrs(props))
            .build();
    }

    protected Card parseFillGapsCard(String str, Optional<File> file) {
        Map<String, List<String>> props = parseProps(str);
        return Card.FillGaps.builder()
            .file(file)
            .order(getBigDecimal(props, ATTR_ORDER, null))
            .priority(getInt(props, ATTR_PRIORITY, 1))
            .createdAt(getInstantOpt(props, ATTR_CREATED_AT))
            .lang(getStr(props, ATTR_LANG, "").trim())
            .descr(getStr(props, ATTR_DESCR, "").trim())
            .text(parseText(getStr(props, ATTR_TEXT, "").trim()))
            .notes(getStr(props, ATTR_NOTES, "").trim())
            .history(parseHistory(props.computeIfAbsent(ATTR_HIST, _ -> List.of())))
            .attrs(extractAttrs(props))
            .build();
    }

    private Map<String, String> extractAttrs(Map<String, List<String>> props) {
        return props.entrySet().stream()
            .filter(e -> e.getKey().startsWith(ATTR_PREFIX))
            .collect(Collectors.toMap(
                e -> e.getKey().substring(ATTR_PREFIX.length()),
                e -> StringUtils.join(e.getValue(), "\n").trim(),
                (_, _) -> {
                    throw new Exn("There was a duplicated attribute name.");
                },
                HashMap::new
            ));
    }

    private String getStr(Map<String, List<String>> props, String propName, String defaultValue) {
        return StringUtils.join(props.computeIfAbsent(propName, _ -> List.of(defaultValue)), "\n");
    }

    private BigDecimal getBigDecimal(Map<String, List<String>> props, String propName, BigDecimal defaultValue) {
        try {
            String resStr = StringUtils.join(props.get(propName), "").trim();
            return new BigDecimal(resStr);
        } catch (Exception _) {
            return defaultValue;
        }
    }

    private int getInt(Map<String, List<String>> props, String propName, int defaultValue) {
        try {
            String resStr = StringUtils.join(props.get(propName), "").trim();
            return Integer.parseInt(resStr);
        } catch (Exception _) {
            return defaultValue;
        }
    }

    private boolean getBool(Map<String, List<String>> props, String propName, boolean defaultValue) {
        String boolStr = StringUtils.join(
            props.computeIfAbsent(propName, _ -> List.of(defaultValue + "")),
            "\n"
        ).trim();
        if (StringUtils.isEmpty(boolStr)) {
            return defaultValue;
        } else if ("y".equalsIgnoreCase(boolStr) || "true".equalsIgnoreCase(boolStr)) {
            return true;
        } else if ("n".equalsIgnoreCase(boolStr) || "false".equalsIgnoreCase(boolStr)) {
            return false;
        } else {
            throw new Exn(format("Cannot parse a boolean value '%s'.", boolStr));
        }
    }

    private OutputFormat getOutputFormat(Map<String, List<String>> props, String propName) {
        String shortName = getStr(props, propName, "").trim();
        return shortName.isEmpty() ? OutputFormat.PLAIN_TEXT : OutputFormat.fromShortName(shortName);
    }

    private Optional<Instant> getInstantOpt(Map<String, List<String>> props, String propName) {
        return Optional.ofNullable(
                props.containsKey(propName)
                    ? getStr(props, propName, "").trim()
                    : null
            )
            .filter(StringUtils::isNotBlank)
            .map(Instant::parse);
    }

    protected List<HistRec> parseHistory(List<String> hist) {
        return hist.stream()
            .map(String::trim)
            .filter(StringUtils::isNotBlank)
            .map(this::parseHistoryRec)
            .toList();
    }

    protected HistRec parseHistoryRec(String str) {
        Matcher matcher = HIST_PATTERN.matcher(str);
        if (!matcher.matches()) {
            throw new Exn(format("Cannot parse a history record: %s", str));
        }
        String notes = matcher.group(6);
        return HistRec.builder()
            .time(Instant.parse(matcher.group(1)))
            .strategy(RepeatStrategyType.valueOf(matcher.group(2)))
            .taskType(matcher.group(3))
            .mark(new BigDecimal(matcher.group(4)))
            .notes(StringUtils.isNotBlank(notes) ? notes.trim() : "")
            .build();
    }

    private String getElemOrEmptyStr(String[] gapParts, int i) {
        if (gapParts.length <= i) {
            return "";
        }
        return gapParts[i].trim();
    }

    protected Map<String, List<String>> parseProps(String str) {
        HashMap<String, List<String>> res = new HashMap<>();
        List<String> buf = new ArrayList<>();
        String key = null;
        for (String line : str.split("\\r?\\n")) {
            if (line.startsWith("###")) {
                if (key != null) {
                    putKeyVal(res, key, buf);
                }
                key = line.trim();
                buf = new ArrayList<>();
                key = processComplexKeyForCardTranslate(key, res);
            } else if (key == null) {
                throw new Exn("key == null");
            } else {
                buf.add(line);
            }
        }
        if (key != null) {
            putKeyVal(res, key, buf);
        }
        return res;
    }

    protected String processComplexKeyForCardTranslate(String key, HashMap<String, List<String>> res) {
        Matcher matcher = TRANSLATE_TEXT_KEY_PATTERN.matcher(key);
        if (!matcher.matches()) {
            return key;
        }
        String newKey = matcher.group(1);
        boolean isText1 = ATTR_TEXT_1.equals(newKey);
        if (matcher.group(2) != null) {
            putKeyVal(res, isText1 ? ATTR_LANG_1 : ATTR_LANG_2, List.of(matcher.group(2)));
            putKeyVal(
                res,
                isText1 ? ATTR_EXACT_MATCH_1 : ATTR_EXACT_MATCH_2,
                matcher.group(3).equals("=") ? List.of("y") : List.of("n")
            );
        }
        if (matcher.group(4) != null) {
            putKeyVal(res, isText1 ? ATTR_TEXT_1_FORMAT : ATTR_TEXT_2_FORMAT, List.of(matcher.group(4)));
        }
        return newKey;
    }

    private void putKeyVal(HashMap<String, List<String>> props, String key, List<String> val) {
        if (!props.containsKey(key)) {
            props.put(key, val);
        } else {
            throw new Exn(format("Duplicated key '%s'.", key));
        }
    }

    @SneakyThrows
    private List<Card> loadCards(File dir, Func<Path, Stream<Path>> dirToStream) {
        try (Stream<Path> stream = dirToStream.apply(dir.toPath())) {
            return stream
                .map(Path::toFile)
                .filter(File::isFile)
                .filter(file -> file.getName().endsWith(CARD_EXTENSION))
                .map(this::loadCard)
                .toList();
        }
    }

    private BigDecimal getOrderForNewCard(File dir) {
        BigDecimal maxExistingOrder = loadCardsNonRec(dir).stream()
            .map(Card::getOrder)
            .filter(Objects::nonNull)
            .max(BigDecimal::compareTo)
            .orElse(BigDecimal.ZERO);
        return getNextOrder(maxExistingOrder);
    }

    protected BigDecimal getNextOrder(BigDecimal prevOrder) {
        return prevOrder.setScale(0, RoundingMode.UP).add(BigDecimal.ONE);
    }

    private String nullToEmptyStr(Object obj) {
        return obj == null ? "" : obj.toString();
    }
}
