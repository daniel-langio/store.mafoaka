package com.mafoaka.store.repository.jpa;

import com.mafoaka.store.model.site.FeaturedFilter;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaFeaturedFilterRepository extends JpaRepository<FeaturedFilter, UUID> {
    List<FeaturedFilter> findAllByOrderByPositionAsc();
}
