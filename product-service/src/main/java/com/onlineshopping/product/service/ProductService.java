package com.onlineshopping.product.service;

import com.onlineshopping.product.dto.ProductRequest;
import com.onlineshopping.product.dto.ProductResponse;
import java.util.List;

/**
 * Service interface defining product catalog and stock management operations.
 */
public interface ProductService {

    ProductResponse createProduct(ProductRequest request);

    List<ProductResponse> getAllProducts();

    ProductResponse getProductById(Long id);

    ProductResponse updateProduct(Long id, ProductRequest request);

    void deleteProduct(Long id);

    List<ProductResponse> searchProductsByName(String name);

    List<ProductResponse> getProductsByCategory(String category);

    ProductResponse reduceStock(Long id, Integer quantity);

    ProductResponse restoreStock(Long id, Integer quantity);
}
