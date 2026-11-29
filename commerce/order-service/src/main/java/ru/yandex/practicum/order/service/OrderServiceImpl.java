package ru.yandex.practicum.order.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.order.dto.CreateOrderRequest;
import ru.yandex.practicum.order.dto.OrderDto;
import ru.yandex.practicum.order.entity.Order;
import ru.yandex.practicum.order.exception.NotFoundException;
import ru.yandex.practicum.order.mapper.OrderMapper;
import ru.yandex.practicum.order.repository.OrderRepository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orders;
    private final OrderMapper mapper;

    @Override
    @Transactional
    public OrderDto create(CreateOrderRequest request) {
        log.info("Запрос на создание заказа: itemCount={}", request.items().size());
        BigDecimal totalPrice = request.items().stream()
                .map(item -> item.price().multiply(BigDecimal.valueOf(item.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Order order = orders.save(mapper.mapToOrder(request, totalPrice, Instant.now()));
        return mapper.mapToOrderDto(order);
    }

    @Override
    public OrderDto get(Long id) {
        Order order = orders.findById(id).orElseThrow(() -> {
            log.warn("Заказ не найден: orderId={}", id);
            return new NotFoundException("Заказ не найден: " + id);
        });
        return mapper.mapToOrderDto(order);
    }

    @Override
    public List<OrderDto> list() {
        return orders.findAll().stream().map(mapper::mapToOrderDto).toList();
    }

    @Override
    public List<OrderDto> findByEmail(String email) {
        return orders.findByCustomerEmailIgnoreCase(email).stream().map(mapper::mapToOrderDto).toList();
    }
}
