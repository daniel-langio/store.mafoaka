package com.mafoaka.store.repository.jpa;

import com.mafoaka.store.model.article.Article;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface JpaArticleRepository extends JpaRepository<Article, UUID>, JpaSpecificationExecutor<Article> { }
