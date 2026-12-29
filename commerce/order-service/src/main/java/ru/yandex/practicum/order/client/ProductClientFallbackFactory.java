package ru.yandex.practicum.order.client;

import feign.FeignException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.order.exception.NotFoundException;
import ru.yandex.practicum.order.exception.ProductServiceUnavailableException;

@Component
public class ProductClientFallbackFactory implements FallbackFactory<ProductClient> {

    @Override
    public ProductClient create(Throwable cause) {
        return id -> {
            for (Throwable error = cause; error != null; error = error.getCause()) {
                if (error instanceof FeignException.NotFound) {
                    throw new NotFoundException("Товар не найден: " + id);
                }
            }
            throw new ProductServiceUnavailableException("Каталог товаров временно недоступен", cause);
        };
    }
}
