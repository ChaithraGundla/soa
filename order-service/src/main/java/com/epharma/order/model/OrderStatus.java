package com.epharma.order.model;

import java.util.EnumSet;
import java.util.Set;

/** Order lifecycle: PLACED -> CONFIRMED -> PACKED -> SHIPPED -> DELIVERED, or CANCELLED before shipping. */
public enum OrderStatus {
    PLACED, CONFIRMED, PACKED, SHIPPED, DELIVERED, CANCELLED;

    public Set<OrderStatus> allowedNext() {
        return switch (this) {
            case PLACED -> EnumSet.of(CONFIRMED, CANCELLED);
            case CONFIRMED -> EnumSet.of(PACKED, CANCELLED);
            case PACKED -> EnumSet.of(SHIPPED, CANCELLED);
            case SHIPPED -> EnumSet.of(DELIVERED);
            case DELIVERED, CANCELLED -> EnumSet.noneOf(OrderStatus.class);
        };
    }
}
