package org.igye.remem3.app.controllers.beans.dto;

import org.igye.remem3.app.dto.Card;

import java.util.List;

public interface CardListReducer {
    Object reduce(List<Card> cards);
}
