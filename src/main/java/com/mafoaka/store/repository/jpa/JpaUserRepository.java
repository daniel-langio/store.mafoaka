package com.mafoaka.store.repository.jpa;

import com.mafoaka.store.model.user.AppUser;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JpaUserRepository extends JpaRepository<AppUser, UUID> {
    Optional<AppUser> findByEmail(String email);

    boolean existsByEmail(String email);

    Optional<AppUser> findByHandle(String handle);

    boolean existsByHandle(String handle);

    List<AppUser> findByHandleIsNull();
}
