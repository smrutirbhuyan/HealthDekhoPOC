package com.healthdekho.insurance.product.controller;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.healthdekho.insurance.customer.service.CustomerService;
import com.healthdekho.insurance.product.service.ProductService;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final CustomerService customers;
    private final ProductService products;

    public ProductController(CustomerService customers, ProductService products) {
        this.customers = customers;
        this.products = products;
    }

    @GetMapping("/available")
    public java.util.List<ProductService.ProductView> available(Authentication authentication) {
        return products.availableFor(customers.requireByEmail(authentication.getName()));
    }
}