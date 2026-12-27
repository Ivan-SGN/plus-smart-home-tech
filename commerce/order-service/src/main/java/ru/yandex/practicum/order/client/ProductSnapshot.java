package ru.yandex.practicum.order.client;

import java.math.BigDecimal;

public record ProductSnapshot(String name, BigDecimal price) {
}
