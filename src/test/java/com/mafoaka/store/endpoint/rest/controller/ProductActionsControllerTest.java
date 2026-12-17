package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.rest.mapper.ProductActionMapper;
import com.mafoaka.store.endpoint.rest.mapper.ProductMapper;
import com.mafoaka.store.endpoint.rest.validator.product.ProductActionsValidator;
import com.mafoaka.store.exception.ForbiddenException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.product.Product;
import com.mafoaka.store.model.product.ProductAction;
import com.mafoaka.store.model.product.ProductActionResult;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.product.ProductService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class ProductActionsControllerTest extends RestTestSupport {
    private final ProductService products = mock(ProductService.class);
    private final MockMvc mvc = mvc(new ProductActionsController(products, new ProductMapper(), new ProductActionMapper(), new ProductActionsValidator(), currentUser));
    private final AppUser seller = AppUser.builder().id(randomUUID()).build();

    private String body(String action, UUID... ids) {
        return "{\"action\":\"" + action + "\",\"productIds\":[" + String.join(",", java.util.Arrays.stream(ids).map(id -> "\"" + id + "\"").toList()) + "]}";
    }

    @Test void returnsOneResultPerProductDoneOrNot() throws Exception {
        UUID done = randomUUID(), refused = randomUUID();
        signIn(seller);
        Product unlisted = Product.builder().id(done).name("Zine").category("Print").price(new BigDecimal("1500")).color("#89b2c4").listed(false).build();
        when(products.gallery(unlisted)).thenReturn(List.of());
        when(products.apply(ProductAction.UNLIST, List.of(done, refused), seller)).thenReturn(List.of(
                new ProductActionResult(done, ProductAction.UNLIST, unlisted, null),
                new ProductActionResult(refused, ProductAction.UNLIST, null, new ForbiddenException("Only the seller or an admin can unlist this product."))));
        mvc.perform(post("/v1/product-actions").contentType(MediaType.APPLICATION_JSON).content(body("Unlist", done, refused)).principal(principal))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].productId").value(done.toString())).andExpect(jsonPath("$[0].action").value("UNLIST")).andExpect(jsonPath("$[0].status").value(200))
                .andExpect(jsonPath("$[0].product.listed").value(false))
                .andExpect(jsonPath("$[1].status").value(403)).andExpect(jsonPath("$[1].message").value("Only the seller or an admin can unlist this product."))
                .andExpect(jsonPath("$[1].product").doesNotExist());
    }

    @Test void refusesAGuestAndAnInvalidRequest() throws Exception {
        mvc.perform(post("/v1/product-actions").contentType(MediaType.APPLICATION_JSON).content(body("unlist", randomUUID()))).andExpect(status().isUnauthorized());
        signIn(seller);
        mvc.perform(post("/v1/product-actions").contentType(MediaType.APPLICATION_JSON).content(body("explode", randomUUID())).principal(principal))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value("Action must be unlist, relist, archive, restore or delete."));
        mvc.perform(post("/v1/product-actions").contentType(MediaType.APPLICATION_JSON).content(body("delete")).principal(principal)).andExpect(status().isBadRequest());
        mvc.perform(post("/v1/product-actions").contentType(MediaType.APPLICATION_JSON).content("{}").principal(principal)).andExpect(status().isBadRequest());
        mvc.perform(post("/v1/product-actions").contentType(MediaType.APPLICATION_JSON).content("{\"action\":\"delete\",\"productIds\":[\"nope\"]}").principal(principal)).andExpect(status().isBadRequest());
        verify(products, never()).apply(any(), any(), any());
    }

    @Test void whenNothingWasDoneTheStatusIsTheFirstFailureAndTheResultsStayInTheBody() throws Exception {
        UUID first = randomUUID(), second = randomUUID();
        signIn(seller);
        when(products.apply(ProductAction.DELETE, List.of(first, second), seller)).thenReturn(List.of(
                new ProductActionResult(first, ProductAction.DELETE, null, new NotFoundException("Product " + first + " does not exist.")),
                new ProductActionResult(second, ProductAction.DELETE, null, new ForbiddenException("Only the seller or an admin can delete this product."))));
        mvc.perform(post("/v1/product-actions").contentType(MediaType.APPLICATION_JSON).content(body("delete", first, second)).principal(principal))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].status").value(404)).andExpect(jsonPath("$[0].message").value("Product " + first + " does not exist."))
                .andExpect(jsonPath("$[1].status").value(403)).andExpect(jsonPath("$[1].message").value("Only the seller or an admin can delete this product."));
    }
}
