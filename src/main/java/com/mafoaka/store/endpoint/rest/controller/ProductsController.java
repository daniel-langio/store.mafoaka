package com.mafoaka.store.endpoint.rest.controller;

import java.util.ArrayList;
import com.mafoaka.store.endpoint.rest.validator.product.CriteriaValidator;
import com.mafoaka.store.endpoint.rest.mapper.CriterionMapper;
import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.model.product.CreateProduct;
import com.mafoaka.store.endpoint.rest.model.product.CreateProductImage;
import com.mafoaka.store.endpoint.rest.model.product.CreateProductJson;
import com.mafoaka.store.endpoint.rest.model.product.UpdateProduct;
import com.mafoaka.store.endpoint.rest.validator.product.UpdateProductValidator;
import com.mafoaka.store.endpoint.rest.model.product.Photo;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.endpoint.rest.model.product.Product;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.product.CreateProductValidator;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.product.ProductService;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/v1/products")
public class ProductsController {
    private final ProductService products;
    private final ProductMapper mapper;
    private final CreateProductValidator validator;
    private final PageValidator pageValidator;
    private final UpdateProductValidator updateValidator;
    private final CurrentUser currentUser;
    private final CriteriaValidator criteriaValidator;
    private final CriterionMapper criterionMapper;

    public ProductsController(ProductService products, ProductMapper mapper, CreateProductValidator validator, UpdateProductValidator updateValidator,
                              PageValidator pageValidator, CurrentUser currentUser, CriteriaValidator criteriaValidator, CriterionMapper criterionMapper) {
        this.products = products; this.mapper = mapper; this.validator = validator; this.updateValidator = updateValidator; this.pageValidator = pageValidator;
        this.currentUser = currentUser; this.criteriaValidator = criteriaValidator; this.criterionMapper = criterionMapper;
    }

    private Product toRest(com.mafoaka.store.model.product.Product product) { return mapper.toRest(product, products.gallery(product)); }

    @GetMapping
    public List<Product> listProducts(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int pageSize,
                                      @RequestParam(required = false) String category, @RequestParam(required = false) UUID ownerId,
                                      @RequestParam(required = false) String q, @RequestParam(name = "f", required = false) List<String> filters, Principal principal) {
        pageValidator.validate(page, pageSize);
        List<String> tokens = new ArrayList<>(filters == null ? List.of() : filters);
        if (category != null && !category.isBlank()) tokens.add("category:" + category.trim());
        if (ownerId != null) tokens.add("seller:" + ownerId);
        criteriaValidator.validate(tokens);
        return products.list(criterionMapper.toDomain(tokens), q, currentUser.find(principal).orElse(null), page, pageSize).stream().map(this::toRest).toList(); // ponytail: one gallery query per product, join them if pages get large
    }

    /** A product created from JSON has no file, so it is a physical one; photos are added with the images resource. */
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public Product createProductFromJson(@RequestBody(required = false) CreateProductJson product, Principal principal) {
        AppUser seller = currentUser.require(principal);
        CreateProduct request = product == null ? null
                : new CreateProduct(product.name(), product.category(), product.price(), product.color() == null || product.color().isBlank() ? validator.colors().get(0) : product.color(),
                        product.description(), product.deliveryText(), null, null, product.sourceUrl(), product.photoLinks(), null, null, product.videoLink());
        validator.validate(request);
        return toRest(products.publish(mapper.toDomain(request, seller.id())));
    }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(value = "/{productId}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Photo createProductImage(@PathVariable UUID productId, @RequestParam(required = false) MultipartFile image, Principal principal) {
        AppUser actor = currentUser.require(principal);
        if (image == null || image.isEmpty()) throw new BadRequestException("Attach the image as the part named image.");
        return mapper.toRest(products.addPhoto(productId, mapper.toDomain(image), actor));
    }

    /** An image link is stored as is and never fetched: the pages show the image from the link. */
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(value = "/{productId}/images", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Photo createProductImageFromLink(@PathVariable UUID productId, @RequestBody(required = false) CreateProductImage image, Principal principal) {
        AppUser actor = currentUser.require(principal);
        validator.validateImageLink(image == null ? null : image.url());
        return mapper.toRest(products.addPhotoLink(productId, image.url().trim(), actor));
    }

    @DeleteMapping("/{productId}/images/{imageId}")
    public Photo deleteProductImage(@PathVariable UUID productId, @PathVariable UUID imageId, Principal principal) {
        return mapper.toRest(products.removePhoto(productId, imageId, currentUser.require(principal)));
    }

    @PatchMapping(value = "/{productId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Product updateProduct(@PathVariable UUID productId, @RequestBody(required = false) UpdateProduct change, Principal principal) {
        AppUser actor = currentUser.require(principal);
        updateValidator.validate(change);
        return toRest(products.update(productId, mapper.toDomain(change), actor));
    }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Product createProduct(@RequestParam(required = false) String name, @RequestParam(required = false) String category, @RequestParam(required = false) BigDecimal price,
                                 @RequestParam(required = false) String color, @RequestParam(required = false) String description, @RequestParam(required = false) String deliveryText,
                                 @RequestParam(required = false) MultipartFile file, @RequestParam(required = false) List<MultipartFile> photos,
                                 @RequestParam(required = false) String sourceUrl, @RequestParam(required = false) List<String> photoLinks, @RequestParam(required = false) Boolean digital,
                                 @RequestParam(required = false) MultipartFile video, @RequestParam(required = false) String videoLink, Principal principal) {
        AppUser seller = currentUser.require(principal);
        CreateProduct request = new CreateProduct(name, category, price, color, description, deliveryText, file, photos, sourceUrl, photoLinks, digital, video, videoLink);
        validator.validate(request);
        return toRest(products.publish(mapper.toDomain(request, seller.id())));
    }

    @GetMapping("/{productId}")
    public Product getProductById(@PathVariable UUID productId, Principal principal) { return toRest(products.get(productId, currentUser.find(principal).orElse(null))); }

    @DeleteMapping("/{productId}")
    public Product deleteProduct(@PathVariable UUID productId, Principal principal) {
        AppUser actor = currentUser.require(principal);
        Product deleted = toRest(products.get(productId));
        products.delete(productId, actor);
        return deleted;
    }
}
