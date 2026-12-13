package com.mafoaka.store.model.article;

import com.mafoaka.store.model.product.Upload;
import java.util.UUID;

/** An article to write: the cover is optional. */
public record ArticleDraft(UUID authorId, String title, String category, String body, Upload cover, boolean publish) { }
