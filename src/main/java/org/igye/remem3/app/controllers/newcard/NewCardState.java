package org.igye.remem3.app.controllers.newcard;

import lombok.Builder;
import lombok.Getter;
import lombok.With;
import org.igye.remem3.app.components.DirSelectorCmp;

import java.util.List;

@Builder
@Getter
@With
public class NewCardState {
    private final List<String> errors;
    private final DirSelectorCmp dir;
    private final CardDto prevCard;
    private final CardDto card;
    private final boolean showPreview1;
    private final boolean showPreview2;
}
