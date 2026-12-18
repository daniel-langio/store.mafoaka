package com.mafoaka.store.repository;

import com.mafoaka.store.model.user.AppUser;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository {
    Optional<AppUser> findById(UUID id);

    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<AppUser> findByHandle(String handle);

    boolean existsByHandle(String handle);

    List<AppUser> findByHandleIsNull();

    AppUser save(AppUser user);
}
