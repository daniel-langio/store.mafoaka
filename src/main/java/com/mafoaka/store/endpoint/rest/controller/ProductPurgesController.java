package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.ProductActionMapper;
import com.mafoaka.store.endpoint.rest.model.product.ProductPurge;
import com.mafoaka.store.service.product.ProductService;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/product-purges")
public class ProductPurgesController {
    private final ProductService products;
    private final ProductActionMapper mapper;
    private final CurrentUser currentUser;

    public ProductPurgesController(ProductService products, ProductActionMapper mapper, CurrentUser currentUser) { this.products = products; this.mapper = mapper; this.currentUser = currentUser; }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    public ProductPurge createProductPurge(Principal principal) { return mapper.toRest(products.purgeArchived(currentUser.require(principal))); }
}
