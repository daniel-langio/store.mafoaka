package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.rest.mapper.ApiKeyMapper;
import com.mafoaka.store.endpoint.rest.model.apikey.ApiKey;
import com.mafoaka.store.endpoint.rest.model.apikey.CreateApiKey;
import com.mafoaka.store.endpoint.rest.model.apikey.CreatedApiKey;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.apikey.CreateApiKeyValidator;
import com.mafoaka.store.service.apikey.ApiKeyService;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/api-keys")
public class ApiKeysController {
    private final ApiKeyService keys;
    private final ApiKeyMapper mapper;
    private final CreateApiKeyValidator validator;
    private final PageValidator pageValidator;
    private final CurrentUser currentUser;

    public ApiKeysController(ApiKeyService keys, ApiKeyMapper mapper, CreateApiKeyValidator validator, PageValidator pageValidator, CurrentUser currentUser) {
        this.keys = keys; this.mapper = mapper; this.validator = validator; this.pageValidator = pageValidator; this.currentUser = currentUser;
    }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    public CreatedApiKey createApiKey(@RequestBody(required = false) CreateApiKey request, Principal principal) {
        UUID userId = currentUser.require(principal).id();
        validator.validate(request);
        return mapper.toRest(keys.create(userId, request.name().trim()));
    }

    @GetMapping
    public List<ApiKey> listApiKeys(@RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int pageSize, Principal principal) {
        UUID userId = currentUser.require(principal).id();
        pageValidator.validate(page, pageSize);
        return keys.list(userId, page, pageSize).stream().map(mapper::toRest).toList();
    }

    @DeleteMapping("/{apiKeyId}")
    public ApiKey deleteApiKey(@PathVariable UUID apiKeyId, Principal principal) {
        return mapper.toRest(keys.revoke(apiKeyId, currentUser.require(principal)));
    }
}
