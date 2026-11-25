package ru.yandex.practicum.product.service;

import ru.yandex.practicum.product.dto.CategoryDto;
import ru.yandex.practicum.product.dto.CreateCategoryRequest;
import ru.yandex.practicum.product.dto.CreateProductRequest;
import ru.yandex.practicum.product.dto.ProductDto;
import ru.yandex.practicum.product.dto.UpdateProductRequest;

import java.util.List;

public interface CatalogService {

    List<CategoryDto> listCategories();

    CategoryDto getCategory(Long id);

    CategoryDto createCategory(CreateCategoryRequest request);

    List<ProductDto> listProducts();

    ProductDto getProduct(Long id);

    List<ProductDto> listByCategory(Long categoryId);

    List<ProductDto> searchProducts(String query);

    ProductDto createProduct(CreateProductRequest request);

    ProductDto updateProduct(Long id, UpdateProductRequest request);
}
