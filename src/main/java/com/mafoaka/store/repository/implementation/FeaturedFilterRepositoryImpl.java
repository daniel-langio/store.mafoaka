package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.site.FeaturedFilter;
import com.mafoaka.store.repository.FeaturedFilterRepository;
import com.mafoaka.store.repository.jpa.JpaFeaturedFilterRepository;
import java.util.List;
import org.springframework.stereotype.Repository;

@Repository
class FeaturedFilterRepositoryImpl implements FeaturedFilterRepository {
    private final JpaFeaturedFilterRepository jpa;

    FeaturedFilterRepositoryImpl(JpaFeaturedFilterRepository jpa) { this.jpa = jpa; }

    @Override public List<FeaturedFilter> findAllByPosition() { return jpa.findAllByOrderByPositionAsc(); }

    @Override public long count() { return jpa.count(); }

    @Override public FeaturedFilter save(FeaturedFilter filter) { return jpa.save(filter); }
}
