package com.onlineshopping.product.service.impl;

import com.onlineshopping.product.dto.ProductRequest;
import com.onlineshopping.product.dto.ProductResponse;
import com.onlineshopping.product.entity.Product;
import com.onlineshopping.product.exception.DuplicateResourceException;
import com.onlineshopping.product.exception.InsufficientStockException;
import com.onlineshopping.product.exception.ResourceNotFoundException;
import com.onlineshopping.product.repository.ProductRepository;
import com.onlineshopping.product.service.ProductService;
import java.math.BigDecimal;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business logic implementation for Product Service.
 */
@Service
@Transactional
public class ProductServiceImpl implements ProductService {

    private static final Logger log = LoggerFactory.getLogger(ProductServiceImpl.class);

    private final ProductRepository productRepository;

    public ProductServiceImpl(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public ProductResponse createProduct(ProductRequest request) {
        String normalizedName = request.getName().trim();
        validateNonNegativeValues(request.getPrice(), request.getQuantity());

        if (productRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new DuplicateResourceException("Product already exists with name: " + normalizedName);
        }

        Product product = new Product();
        applyRequestToEntity(request, product);

        Product saved = productRepository.save(product);
        log.info("Created product id={} name='{}'", saved.getId(), saved.getName());
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProducts() {
        return productRepository.findAll()
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long id) {
        Product product = findProductOrThrow(id);
        return mapToResponse(product);
    }

    @Override
    public ProductResponse updateProduct(Long id, ProductRequest request) {
        Product existing = findProductOrThrow(id);
        validateNonNegativeValues(request.getPrice(), request.getQuantity());

        String normalizedName = request.getName().trim();
        if (productRepository.existsByNameIgnoreCaseAndIdNot(normalizedName, id)) {
            throw new DuplicateResourceException("Another product already exists with name: " + normalizedName);
        }

        applyRequestToEntity(request, existing);
        Product updated = productRepository.save(existing);
        log.info("Updated product id={} name='{}'", updated.getId(), updated.getName());
        return mapToResponse(updated);
    }

    @Override
    public void deleteProduct(Long id) {
        Product existing = findProductOrThrow(id);
        productRepository.delete(existing);
        log.info("Deleted product id={}", id);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> searchProductsByName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Search query parameter 'name' must not be blank");
        }
        return productRepository.findByNameContainingIgnoreCase(name.trim())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getProductsByCategory(String category) {
        if (category == null || category.isBlank()) {
            throw new IllegalArgumentException("Category must not be blank");
        }
        return productRepository.findByCategoryIgnoreCase(category.trim())
                .stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    public ProductResponse reduceStock(Long id, Integer quantity) {
        validatePositiveStockAdjustment(quantity);
        Product product = findProductOrThrow(id);

        if (product.getQuantity() < quantity) {
            throw new InsufficientStockException(
                    "Insufficient stock for product '" + product.getName()
                            + "' (id=" + id + "). Available: " + product.getQuantity()
                            + ", Requested: " + quantity);
        }

        product.setQuantity(product.getQuantity() - quantity);
        Product updated = productRepository.save(product);
        log.info("Reduced stock for product id={} by {} (remaining={})", id, quantity, updated.getQuantity());
        return mapToResponse(updated);
    }

    @Override
    public ProductResponse restoreStock(Long id, Integer quantity) {
        validatePositiveStockAdjustment(quantity);
        Product product = findProductOrThrow(id);

        product.setQuantity(product.getQuantity() + quantity);
        Product updated = productRepository.save(product);
        log.info("Restored stock for product id={} by {} (available={})", id, quantity, updated.getQuantity());
        return mapToResponse(updated);
    }

    private Product findProductOrThrow(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
    }

    private void validateNonNegativeValues(BigDecimal price, Integer quantity) {
        if (price == null || price.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Product price cannot be negative");
        }
        if (quantity == null || quantity < 0) {
            throw new IllegalArgumentException("Product quantity cannot be negative");
        }
    }

    private void validatePositiveStockAdjustment(Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new IllegalArgumentException("Stock adjustment quantity must be greater than zero");
        }
    }

    private void applyRequestToEntity(ProductRequest request, Product product) {
        product.setName(request.getName().trim());
        product.setDescription(request.getDescription() != null ? request.getDescription().trim() : null);
        product.setCategory(request.getCategory().trim());
        product.setPrice(request.getPrice());
        product.setQuantity(request.getQuantity());
        product.setImageUrl(request.getImageUrl() != null ? request.getImageUrl().trim() : null);
    }

    private ProductResponse mapToResponse(Product product) {
        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getCategory(),
                product.getPrice(),
                product.getQuantity(),
                product.getImageUrl(),
                product.getCreatedAt(),
                product.getUpdatedAt()
        );
    }
}
