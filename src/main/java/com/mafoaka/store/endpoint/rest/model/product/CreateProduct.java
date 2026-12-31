package com.mafoaka.store.endpoint.rest.model.product;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.web.multipart.MultipartFile;

public record CreateProduct(String name, String category, BigDecimal price, String color, String description, String deliveryText,
                            MultipartFile file, List<MultipartFile> photos, String sourceUrl, List<String> photoLinks, Boolean digital, MultipartFile video, String videoLink) { }
