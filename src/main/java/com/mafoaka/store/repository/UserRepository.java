package com.mafoaka.store.repository;

import com.mafoaka.store.model.user.AppUser;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {
    Optional<AppUser> findById(UUID id);

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    AppUser save(AppUser user);
}
