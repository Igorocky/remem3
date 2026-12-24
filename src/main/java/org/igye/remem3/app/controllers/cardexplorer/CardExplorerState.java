package org.igye.remem3.app.controllers.cardexplorer;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;
import lombok.With;
import org.apache.commons.lang3.tuple.Pair;
import org.igye.remem3.app.components.DirSelectorCmp;
import org.igye.remem3.app.components.PrioritySelectorCmp;
import org.igye.remem3.app.controllers.beans.dto.CardFilter;
import org.igye.remem3.app.dto.Card;
import org.igye.remem3.app.state.StateIdAware;

import java.util.List;
import java.util.Optional;

@Builder
@Getter
public class CardExplorerState implements StateIdAware {
    @Setter
    private String stateId;
    private final DirSelectorCmp dir;
    private final PrioritySelectorCmp priorities;
    private final boolean sortAsc;
    private final boolean recursive;
    private final String filter;
    private final List<Pair<String, CardFilter>> allCardFilters;
    //empty means "All cards"
    private final Optional<Pair<String, CardFilter>> selectedCardFilter;
    @With
    private List<Card> cards;
    @With
    @Builder.Default
    private Optional<CardPropEdit> propEdit = Optional.empty();
    @With
    @Builder.Default
    private Optional<CardEdit> cardEdit = Optional.empty();
    @With
    @Builder.Default
    private Optional<String> scrollToId = Optional.empty();
}
