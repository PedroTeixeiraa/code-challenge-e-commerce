package com.example.ecommerce.product.api;

import java.util.List;

public record ProductPage(
    List<Product> content, int number, int size, long totalElements, long totalPages) {}
