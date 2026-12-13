package com.mafoaka.store.repository.implementation;

import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.repository.UserRepository;
import com.mafoaka.store.repository.jpa.JpaUserRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

@Repository
class UserRepositoryImpl implements UserRepository {
    private final JpaUserRepository jpa;

    UserRepositoryImpl(JpaUserRepository jpa) { this.jpa = jpa; }

    @Override public Optional<AppUser> findById(UUID id) { return jpa.findById(id); }

    @Override public Optional<AppUser> findByEmail(String email) { return jpa.findByEmail(email); }

    @Override public boolean existsByEmail(String email) { return jpa.existsByEmail(email); }

    @Override public AppUser save(AppUser user) { return jpa.save(user); }
}
