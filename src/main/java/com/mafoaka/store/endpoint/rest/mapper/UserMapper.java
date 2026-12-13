package com.mafoaka.store.endpoint.rest.mapper;

import com.mafoaka.store.endpoint.rest.model.user.User;
import com.mafoaka.store.model.user.AppUser;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {
    public User toRest(AppUser user) { return new User(user.id(), user.displayName(), user.role().name()); }
}
