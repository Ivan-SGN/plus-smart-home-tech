package ru.yandex.practicum.product.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import ru.yandex.practicum.product.dto.CreateProductRequest;
import ru.yandex.practicum.product.dto.ProductDto;
import ru.yandex.practicum.product.dto.UpdateProductRequest;
import ru.yandex.practicum.product.service.CatalogService;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final CatalogService catalog;

    public ProductController(CatalogService catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    public List<ProductDto> listProducts() {
        return catalog.listProducts();
    }

    @GetMapping("/{id}")
    public ProductDto getProduct(@PathVariable("id") Long id) {
        return catalog.getProduct(id);
    }

    @GetMapping("/category/{categoryId}")
    public List<ProductDto> listByCategory(@PathVariable("categoryId") Long categoryId) {
        return catalog.listByCategory(categoryId);
    }

    @GetMapping("/search")
    public List<ProductDto> searchProducts(@RequestParam("query") String query) {
        return catalog.searchProducts(query);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDto createProduct(@Valid @RequestBody CreateProductRequest request) {
        return catalog.createProduct(request);
    }

    @PatchMapping("/{id}")
    public ProductDto updateProduct(@PathVariable("id") Long id, @Valid @RequestBody UpdateProductRequest request) {
        return catalog.updateProduct(id, request);
    }
}
