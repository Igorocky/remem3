package org.igye.remem3.app.controllers.newcard;

import lombok.RequiredArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;
import org.igye.remem3.app.Cache;
import org.igye.remem3.app.CardUtils;
import org.igye.remem3.app.components.impl.DirSelectorCmpImpl;
import org.igye.remem3.app.controllers.makenewdir.State;
import org.igye.remem3.app.dto.Card;
import org.igye.remem3.app.state.StateUpdater;
import org.igye.remem3.html.HtmlBuilder;
import org.igye.remem3.web.RequestParams;

import java.io.File;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;

import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.ACT_CARD_TRANSLATE_RESTORE_PREV_EXAMPLE1;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.ACT_CARD_TRANSLATE_RESTORE_PREV_EXAMPLE2;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.ACT_CARD_TRANSLATE_RESTORE_PREV_TEXT1;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.ACT_CARD_TRANSLATE_RESTORE_PREV_TEXT2;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.ACT_CARD_TRANSLATE_TOGGLE_PREVIEW_1;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.ACT_CARD_TRANSLATE_TOGGLE_PREVIEW_2;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.ACT_CREATE_CARD;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.PAR_CARD_FILL_GAPS_LANG;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.PAR_CARD_TRANSLATE_EXACT_MATCH_1;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.PAR_CARD_TRANSLATE_EXACT_MATCH_2;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.PAR_CARD_TRANSLATE_FORMAT_1;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.PAR_CARD_TRANSLATE_FORMAT_2;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.PAR_CARD_TRANSLATE_LANG_1;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.PAR_CARD_TRANSLATE_LANG_2;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.PAR_CARD_TYPE;
import static org.igye.remem3.app.controllers.newcard.NewCardRenderer.PAR_DIR_TO_SAVE_NEW_CARD_TO;

@RequiredArgsConstructor
public class NewCardUpdater extends HtmlBuilder implements StateUpdater<NewCardState> {

    private final Cache cache;
    private final NewCardUtils newCardUtils;
    private final CardUtils cardUtils;


    @Override
    public Object update(NewCardState state, RequestParams params) {
        //todo: merge the previous and the new states instead of discarding the previous state
        state = newCardUtils.readStateFromParams(params).withPrevCard(state.getPrevCard());
        if (state.getDir().isMkDirRequest()) {
            NewCardState finalState = state;
            return State.builder()
                .parentDir(((DirSelectorCmpImpl) state.getDir()).clone().setReadOnly(true))
                .onComplete(newDir -> finalState.withDir(((DirSelectorCmpImpl) finalState.getDir()).setPath(newDir)))
                .onCancel(state)
                .build();
        } else if (params.hasParam(ACT_CREATE_CARD)) {
            state = saveCard(state);
            if (CollectionUtils.isEmpty(state.getErrors())) {
                cacheSomeSavedParams(state);
                state = state.withPrevCard(state.getCard());
                state = clearParamsAfterSave(state);
            }
        } else if (params.hasParam(ACT_CARD_TRANSLATE_RESTORE_PREV_TEXT1)) {
            state = actCardTrRestorePrev(state, CardDto.Translate::getText1, CardDto.Translate::withText1);
        } else if (params.hasParam(ACT_CARD_TRANSLATE_RESTORE_PREV_EXAMPLE1)) {
            state = actCardTrRestorePrev(state, CardDto.Translate::getExample1, CardDto.Translate::withExample1);
        } else if (params.hasParam(ACT_CARD_TRANSLATE_RESTORE_PREV_TEXT2)) {
            state = actCardTrRestorePrev(state, CardDto.Translate::getText2, CardDto.Translate::withText2);
        } else if (params.hasParam(ACT_CARD_TRANSLATE_RESTORE_PREV_EXAMPLE2)) {
            state = actCardTrRestorePrev(state, CardDto.Translate::getExample2, CardDto.Translate::withExample2);
        } else if (params.hasParam(ACT_CARD_TRANSLATE_TOGGLE_PREVIEW_1)) {
            state = state.withShowPreview1(!state.isShowPreview1());
        } else if (params.hasParam(ACT_CARD_TRANSLATE_TOGGLE_PREVIEW_2)) {
            state = state.withShowPreview2(!state.isShowPreview2());
        }
        return state;
    }

    private <T> NewCardState actCardTrRestorePrev(
        NewCardState st,
        Function<CardDto.Translate, T> getter,
        BiFunction<CardDto.Translate, T, CardDto.Translate> setter
    ) {
        if (st.getPrevCard() == null) {
            return st;
        }
        return switch (st.getCard()) {
            case CardDto.Translate card -> switch (st.getPrevCard()) {
                case CardDto.Translate prevCard -> st.withCard(setter.apply(card, getter.apply(prevCard)));
                case CardDto.FillGaps _ -> st;
            };
            case CardDto.FillGaps _ -> st;
        };
    }

    private NewCardState saveCard(NewCardState st) {
        try {
            String dirStr = st.getDir().getSelectedDirectoryStr();
            File dir = new File(dirStr);
            if (!dir.exists()) {
                dir.mkdirs();
                if (!dir.exists()) {
                    return st.withErrors(List.of("Cannot create a directory: %s".formatted(dirStr)));
                }
            } else if (!dir.isDirectory()) {
                return st.withErrors(List.of("Not a directory: %s".formatted(dirStr)));
            }
            CardDto cardDto = st.getCard();
            Card card = cardUtils.makeCard(cardDto);
            List<String> errors = cardUtils.validateCard(card);
            if (CollectionUtils.isNotEmpty(errors)) {
                return st.withErrors(errors);
            }
            cardUtils.saveCard(new File(dir, cardUtils.makeFileNameForCard(card)), card);
            return st;
        } catch (Exception ex) {
            return st.withErrors(List.of(ex.getMessage()));
        }
    }

    private void cacheSomeSavedParams(NewCardState st) {
        cache.put(PAR_CARD_TYPE, st.getCard().getType().getCode());
        cache.put(PAR_DIR_TO_SAVE_NEW_CARD_TO, st.getDir().getSelectedDirectoryStr());
        int _ = switch (st.getCard()) {
            case CardDto.FillGaps dto -> {
                cache.put(PAR_CARD_FILL_GAPS_LANG, dto.getLang());
                yield 1;
            }
            case CardDto.Translate dto -> {
                cache.put(PAR_CARD_TRANSLATE_LANG_1, dto.getLang1());
                cache.put(PAR_CARD_TRANSLATE_EXACT_MATCH_1, dto.isExactMatch1());
                cache.put(PAR_CARD_TRANSLATE_FORMAT_1, dto.getText1OutputFormat().getShortName());
                cache.put(PAR_CARD_TRANSLATE_LANG_2, dto.getLang2());
                cache.put(PAR_CARD_TRANSLATE_EXACT_MATCH_2, dto.isExactMatch2());
                cache.put(PAR_CARD_TRANSLATE_FORMAT_2, dto.getText2OutputFormat().getShortName());
                yield 1;
            }
        };
    }

    private NewCardState clearParamsAfterSave(NewCardState st) {
        return st.withShowPreview1(false).withShowPreview2(false).withCard(
            switch (st.getCard()) {
                case CardDto.FillGaps c -> c.withText("");
                case CardDto.Translate c -> c.withText1("").withExample1("").withText2("").withExample2("");
            }
        );
    }
}
