package com.mafoaka.store.endpoint.rest.model.article;

import org.springframework.web.multipart.MultipartFile;

public record CreateArticle(String title, String category, String body, MultipartFile cover, boolean publish) { }
