package ru.yandex.practicum.product.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.product.dto.*;
import ru.yandex.practicum.product.entity.Category;
import ru.yandex.practicum.product.entity.Product;
import ru.yandex.practicum.product.exception.NotFoundException;
import ru.yandex.practicum.product.mapper.CategoryMapper;
import ru.yandex.practicum.product.mapper.ProductMapper;
import ru.yandex.practicum.product.repository.CategoryRepository;
import ru.yandex.practicum.product.repository.ProductRepository;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogServiceImpl implements CatalogService {

    private final CategoryRepository categories;
    private final ProductRepository products;

    private final CategoryMapper categoryMapper;
    private final ProductMapper productMapper;

    @Override
    public List<CategoryDto> listCategories() {
        return categories.findAll().stream().map(categoryMapper::mapToCategoryDto).toList();
    }

    @Override
    public CategoryDto getCategory(Long id) {
        return categoryMapper.mapToCategoryDto(requireCategory(id));
    }

    @Override
    @Transactional
    public CategoryDto createCategory(CreateCategoryRequest request) {
        log.info("Запрос на создание категории");
        Category category = categories.save(categoryMapper.mapToCategory(request));
        return categoryMapper.mapToCategoryDto(category);
    }

    @Override
    public List<ProductDto> listProducts() {
        return products.findByActiveTrue().stream().map(productMapper::mapToProductDto).toList();
    }

    @Override
    public ProductDto getProduct(Long id) {
        return productMapper.mapToProductDto(requireProduct(id));
    }

    @Override
    public List<ProductDto> listByCategory(Long categoryId) {
        requireCategory(categoryId);
        return products.findByCategoryIdAndActiveTrue(categoryId).stream()
                .map(productMapper::mapToProductDto)
                .toList();
    }

    @Override
    public List<ProductDto> searchProducts(String query) {
        return products.findByNameContainingIgnoreCaseAndActiveTrue(query).stream()
                .map(productMapper::mapToProductDto)
                .toList();
    }

    @Override
    @Transactional
    public ProductDto createProduct(CreateProductRequest request) {
        log.info("Запрос на создание товара: categoryId={}", request.categoryId());
        Category category = request.categoryId() == null ? null : requireCategory(request.categoryId());
        Product product = products.save(productMapper.mapToProduct(request, category));
        return productMapper.mapToProductDto(product);
    }

    @Override
    @Transactional
    public ProductDto updateProduct(Long id, UpdateProductRequest request) {
        log.info("Запрос на изменение товара: productId={}", id);
        Product product = requireProduct(id);
        if (request.categoryId() != null) {
            product.setCategory(requireCategory(request.categoryId()));
        }
        productMapper.updateProduct(request, product);
        return productMapper.mapToProductDto(product);
    }

    private Category requireCategory(Long id) {
        return categories.findById(id)
                .orElseThrow(() -> {
                    log.warn("Категория не найдена: categoryId={}", id);
                    return new NotFoundException("Категория не найдена: " + id);
                });
    }

    private Product requireProduct(Long id) {
        return products.findById(id)
                .orElseThrow(() -> {
                    log.warn("Товар не найден: productId={}", id);
                    return new NotFoundException("Товар не найден: " + id);
                });
    }
}
