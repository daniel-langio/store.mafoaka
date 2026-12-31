package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.mapper.VideoMapper;
import com.mafoaka.store.endpoint.rest.model.video.CreateVideoLink;
import com.mafoaka.store.endpoint.rest.model.video.Video;
import com.mafoaka.store.endpoint.rest.validator.product.CreateProductValidator;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.product.ProductService;
import com.mafoaka.store.service.video.VideoResolver;
import com.mafoaka.store.service.video.VideoStore;
import java.security.Principal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class VideosController {
    private final ProductService products;
    private final VideoStore store;
    private final VideoResolver resolver;
    private final VideoMapper mapper;
    private final ProductMapper productMapper;
    private final CreateProductValidator validator;
    private final CurrentUser currentUser;

    public VideosController(ProductService products, VideoStore store, VideoResolver resolver, VideoMapper mapper, ProductMapper productMapper,
                            CreateProductValidator validator, CurrentUser currentUser) {
        this.products = products; this.store = store; this.resolver = resolver; this.mapper = mapper; this.productMapper = productMapper;
        this.validator = validator; this.currentUser = currentUser;
    }

    private Video toRest(Product product, Instant deletedAt) {
        return resolver.of(product).map(video -> mapper.toRest(video, deletedAt)).orElseThrow(() -> new NotFoundException("Product " + product.id() + " has no video."));
    }

    @GetMapping("/v1/videos/{videoKey}")
    public ResponseEntity<Resource> getVideo(@PathVariable String videoKey) { return mapper.toResponse(store.read(videoKey)); }

    @GetMapping("/v1/products/{productId}/video")
    public Video getProductVideo(@PathVariable UUID productId, Principal principal) {
        return toRest(products.get(productId, currentUser.find(principal).orElse(null)), null);
    }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(value = "/v1/products/{productId}/video", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Video createProductVideo(@PathVariable UUID productId, @RequestParam(required = false) MultipartFile video, Principal principal) {
        AppUser actor = currentUser.require(principal);
        if (video == null || video.isEmpty()) throw new BadRequestException("Attach the video as the part named video.");
        return toRest(products.setVideoUpload(productId, productMapper.toDomain(video), actor), null);
    }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping(value = "/v1/products/{productId}/video", consumes = MediaType.APPLICATION_JSON_VALUE)
    public Video createProductVideoFromLink(@PathVariable UUID productId, @RequestBody(required = false) CreateVideoLink link, Principal principal) {
        AppUser actor = currentUser.require(principal);
        validator.validateVideoLink(link == null ? null : link.url());
        return toRest(products.setVideoLink(productId, link.url().trim(), actor), null);
    }

    @DeleteMapping("/v1/products/{productId}/video")
    public Video deleteProductVideo(@PathVariable UUID productId, Principal principal) {
        return toRest(products.removeVideo(productId, currentUser.require(principal)), Instant.now());
    }
}
