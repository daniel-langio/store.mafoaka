package com.mafoaka.store.endpoint.rest.validator.user;

import com.mafoaka.store.endpoint.rest.model.user.CreateUser;
import com.mafoaka.store.exception.BadRequestException;
import org.springframework.stereotype.Component;

@Component
public class CreateUserValidator {
    public void validate(CreateUser user) {
        if (user == null) throw new BadRequestException("The user is required.");
        String email = user.email() == null ? "" : user.email().trim();
        String name = user.name() == null ? "" : user.name().trim();
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$") || email.length() > 254) throw new BadRequestException("Enter a valid email.");
        if (name.isEmpty() || name.length() > 60) throw new BadRequestException("Name must be 1-60 characters.");
        if (user.password() == null || user.password().length() < 8 || user.password().length() > 72) throw new BadRequestException("Password must be 8-72 characters.");
    }
}
