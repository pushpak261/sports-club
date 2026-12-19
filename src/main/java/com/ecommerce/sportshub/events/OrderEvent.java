package com.ecommerce.sportshub.events;

public record OrderEvent(String eventId, String type, Long orderId, Long itemId) {}
