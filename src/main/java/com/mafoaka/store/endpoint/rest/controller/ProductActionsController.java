package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.ProductActionMapper;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.model.product.CreateProductActions;
import com.mafoaka.store.endpoint.rest.model.product.ProductActionResult;
import com.mafoaka.store.endpoint.rest.validator.product.ProductActionsValidator;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.product.ProductService;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/product-actions")
public class ProductActionsController {
    private final ProductService products;
    private final ProductMapper productMapper;
    private final ProductActionMapper mapper;
    private final ProductActionsValidator validator;
    private final CurrentUser currentUser;

    public ProductActionsController(ProductService products, ProductMapper productMapper, ProductActionMapper mapper, ProductActionsValidator validator, CurrentUser currentUser) {
        this.products = products; this.productMapper = productMapper; this.mapper = mapper; this.validator = validator; this.currentUser = currentUser;
    }

    /** 200 when at least one action was done; when none was, the status of the first failure, with the same list of results. */
    @PostMapping
    public ResponseEntity<List<ProductActionResult>> createProductActions(@RequestBody(required = false) CreateProductActions request, Principal principal) {
        AppUser actor = currentUser.require(principal);
        validator.validate(request);
        List<com.mafoaka.store.model.product.ProductActionResult> results = products.apply(mapper.toDomain(request), request.productIds(), actor);
        HttpStatus status = results.stream().anyMatch(result -> result.error() == null) ? HttpStatus.OK : results.get(0).error().status();
        return ResponseEntity.status(status).body(results.stream()
                .map(result -> mapper.toRest(result, result.product() == null ? null : productMapper.toRest(result.product(), products.gallery(result.product())))).toList());
    }
}
