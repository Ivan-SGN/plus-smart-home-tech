package ru.yandex.practicum.inventory.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.inventory.dto.InventoryDto;
import ru.yandex.practicum.inventory.dto.ReserveRequest;
import ru.yandex.practicum.inventory.dto.ReserveResponse;
import ru.yandex.practicum.inventory.dto.UpdateInventoryRequest;
import ru.yandex.practicum.inventory.entity.Inventory;
import ru.yandex.practicum.inventory.exception.InventoryConflictException;
import ru.yandex.practicum.inventory.exception.NotFoundException;
import ru.yandex.practicum.inventory.mapper.InventoryMapper;
import ru.yandex.practicum.inventory.repository.InventoryRepository;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InventoryServiceImpl implements InventoryService {

    private static final String UNIQUE_VIOLATION = "23505";

    private final InventoryRepository inventory;
    private final InventoryMapper mapper;

    @Override
    @Transactional
    public InventoryDto create(UpdateInventoryRequest request) {
        log.info("Запрос на создание остатка: productId={}, quantity={}",
                request.productId(), request.quantity());
        try {
            Inventory stock = inventory.saveAndFlush(mapper.mapToInventory(request));
            return mapper.mapToInventoryDto(stock);
        } catch (DataIntegrityViolationException e) {
            if (e.getCause() instanceof ConstraintViolationException violation
                    && UNIQUE_VIOLATION.equals(violation.getSQLState())) {
                throw new InventoryConflictException("Запись об остатках уже существует для товара " + request.productId());
            }
            throw e;
        }
    }

    @Override
    @Transactional
    public InventoryDto update(UpdateInventoryRequest request) {
        log.info("Запрос на изменение остатка: productId={}, quantity={}",
                request.productId(), request.quantity());
        Inventory stock = requireInventory(request.productId());
        stock.changeQuantity(request.quantity());
        return mapper.mapToInventoryDto(stock);
    }

    @Override
    @Transactional
    public ReserveResponse reserve(ReserveRequest request) {
        log.info("Запрос на резервирование: productId={}, quantity={}",
                request.productId(), request.quantity());
        Inventory stock = requireInventory(request.productId());
        stock.reserve(request.quantity());
        return mapper.mapToReserveResponse(stock);
    }

    @Override
    public List<InventoryDto> list() {
        return inventory.findAll().stream().map(mapper::mapToInventoryDto).toList();
    }

    @Override
    public InventoryDto get(Long productId) {
        return mapper.mapToInventoryDto(requireInventory(productId));
    }

    private Inventory requireInventory(Long productId) {
        return inventory.findByProductId(productId)
                .orElseThrow(() -> {
                    log.warn("Остаток не найден: productId={}", productId);
                    return new NotFoundException("Остаток не найден для товара " + productId);
                });
    }
}
