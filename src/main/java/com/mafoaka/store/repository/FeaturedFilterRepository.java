package com.mafoaka.store.repository;

import com.mafoaka.store.model.site.FeaturedFilter;
import java.util.List;

public interface FeaturedFilterRepository {
    List<FeaturedFilter> findAllByPosition();

    long count();

    FeaturedFilter save(FeaturedFilter filter);
}
