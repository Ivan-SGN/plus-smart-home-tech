package ru.yandex.practicum.inventory.entity;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import ru.yandex.practicum.inventory.exception.InsufficientStockException;
import ru.yandex.practicum.inventory.exception.InventoryConflictException;

@Entity
@Table(name = "inventory")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Inventory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false)
    private Long productId;

    @Column(nullable = false)
    private int quantity;

    @Column(nullable = false)
    private int reservedQuantity;

    @Version
    @Column(nullable = false)
    private long version;

    public Inventory(Long productId, int quantity) {
        this.productId = productId;
        this.quantity = quantity;
    }

    public int getAvailableQuantity() {
        return quantity - reservedQuantity;
    }

    public void changeQuantity(int newQuantity) {
        if (newQuantity < reservedQuantity) {
            throw new InventoryConflictException("Остаток не может быть меньше резерва: " + reservedQuantity);
        }
        quantity = newQuantity;
    }

    public void reserve(int requestedQuantity) {
        if (requestedQuantity > getAvailableQuantity()) {
            throw new InsufficientStockException("Недостаточно товара для резерва. Доступно: " + getAvailableQuantity());
        }
        reservedQuantity += requestedQuantity;
    }
}
