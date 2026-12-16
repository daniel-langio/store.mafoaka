package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.rest.mapper.UserMapper;
import com.mafoaka.store.endpoint.rest.model.user.CreateUser;
import com.mafoaka.store.endpoint.rest.model.user.User;
import com.mafoaka.store.endpoint.rest.validator.user.CreateUserValidator;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.service.user.UserService;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/users")
public class UsersController {
    private final UserService users;
    private final UserMapper mapper;
    private final CreateUserValidator validator;

    public UsersController(UserService users, UserMapper mapper, CreateUserValidator validator) { this.users = users; this.mapper = mapper; this.validator = validator; }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    public User createUser(@RequestBody(required = false) CreateUser user) {
        validator.validate(user);
        return mapper.toRest(users.register(user.email(), user.name(), user.password(), Role.USER));
    }

    @GetMapping("/{userId}")
    public User getUserById(@PathVariable UUID userId) {
        return mapper.toRest(users.findById(userId).orElseThrow(() -> new NotFoundException("User " + userId + " does not exist.")));
    }
}
