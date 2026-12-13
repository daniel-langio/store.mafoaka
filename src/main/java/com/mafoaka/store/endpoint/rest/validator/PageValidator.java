package com.mafoaka.store.endpoint.rest.validator;

import com.mafoaka.store.exception.BadRequestException;
import org.springframework.stereotype.Component;

@Component
public class PageValidator {
    public void validate(int page, int pageSize) {
        if (page < 1) throw new BadRequestException("page must be at least 1.");
        if (pageSize < 1 || pageSize > 500) throw new BadRequestException("pageSize must be between 1 and 500.");
    }
}
