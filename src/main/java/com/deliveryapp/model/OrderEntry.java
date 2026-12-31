package com.deliveryapp.model;

/** Port of {@code std::pair<std::string, Order>}: tracking ID plus a copy of the order. */
public record OrderEntry(String trackingId, Order order) {
}
