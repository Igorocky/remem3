package org.igye.remem3.app.controllers.beans.dto;

import org.igye.remem3.app.dto.Card;

public interface CardFilter {
    void init();

    boolean match(Card card);

    default CardFilter not() {
        CardFilter self = this;
        return new CardFilter() {
            @Override
            public void init() {
                self.init();
            }

            @Override
            public boolean match(Card card) {
                return !self.match(card);
            }

            @Override
            public String toString() {
                return "NOT (%s)".formatted(self);
            }
        };
    }

    default CardFilter and(CardFilter other) {
        CardFilter self = this;
        return new CardFilter() {
            @Override
            public void init() {
                self.init();
                other.init();
            }

            @Override
            public boolean match(Card card) {
                return self.match(card) && other.match(card);
            }

            @Override
            public String toString() {
                return "(%s AND %s)".formatted(self, other);
            }
        };
    }

    default CardFilter or(CardFilter other) {
        CardFilter self = this;
        return new CardFilter() {
            @Override
            public void init() {
                self.init();
                other.init();
            }

            @Override
            public boolean match(Card card) {
                return self.match(card) || other.match(card);
            }

            @Override
            public String toString() {
                return "(%s OR %s)".formatted(self, other);
            }
        };
    }
}
