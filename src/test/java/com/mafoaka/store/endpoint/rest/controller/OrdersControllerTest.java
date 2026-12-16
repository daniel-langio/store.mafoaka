package com.mafoaka.store.endpoint.rest.controller;

import static java.util.UUID.randomUUID;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.mafoaka.store.endpoint.SessionCart;
import com.mafoaka.store.endpoint.rest.mapper.OrderMapper;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.order.CreateOrderValidator;
import com.mafoaka.store.exception.BadGatewayException;
import com.mafoaka.store.exception.NotFoundException;
import com.mafoaka.store.model.cart.Cart;
import com.mafoaka.store.model.order.Download;
import com.mafoaka.store.model.order.OrderRecord;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.order.OrderService;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

class OrdersControllerTest extends RestTestSupport {
    private final OrderService orders = mock(OrderService.class);
    private final MockMvc mvc = mvc(new OrdersController(orders, new OrderMapper(), new CreateOrderValidator(), new PageValidator(), currentUser, new SessionCart()));

    private OrderRecord order(UUID id) { return OrderRecord.builder().id(id).customerName("Hery").email("h@x.io").total(new BigDecimal("2500")).payUrl("https://pay").build(); }

    @Test void checksOutTheCartOfAGuest() throws Exception {
        UUID id = randomUUID();
        when(orders.checkout(any(Cart.class), isNull(), eq("Hery"), eq("h@x.io"))).thenReturn(order(id));
        mvc.perform(post("/v1/orders").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Hery\",\"email\":\"h@x.io\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id.toString())).andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.payUrl").value("https://pay")).andExpect(jsonPath("$.total").value(2500));
    }

    @Test void checksOutAsTheSignedInUser() throws Exception {
        AppUser user = AppUser.builder().id(randomUUID()).build();
        signIn(user);
        when(orders.checkout(any(Cart.class), eq(user.id()), eq("Hery"), eq("h@x.io"))).thenReturn(order(randomUUID()));
        mvc.perform(post("/v1/orders").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Hery\",\"email\":\"h@x.io\"}").principal(principal)).andExpect(status().isCreated());
    }

    @Test void checkoutRefusesAnInvalidBodyAndReportsAPaymentFailureAsBadGateway() throws Exception {
        mvc.perform(post("/v1/orders").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\",\"email\":\"h@x.io\"}")).andExpect(status().isBadRequest());
        when(orders.checkout(any(Cart.class), isNull(), eq("Hery"), eq("h@x.io"))).thenThrow(new BadGatewayException("Payments are not configured."));
        mvc.perform(post("/v1/orders").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Hery\",\"email\":\"h@x.io\"}"))
                .andExpect(status().isBadGateway()).andExpect(jsonPath("$.message").value("Payments are not configured."));
    }

    @Test void getsAnOrderOrNotFound() throws Exception {
        UUID id = randomUUID(), missing = randomUUID();
        when(orders.findById(id)).thenReturn(order(id));
        when(orders.findById(missing)).thenThrow(new NotFoundException("Order " + missing + " does not exist."));
        mvc.perform(get("/v1/orders/" + id)).andExpect(status().isOk()).andExpect(jsonPath("$.customerName").value("Hery"));
        mvc.perform(get("/v1/orders/" + missing)).andExpect(status().isNotFound());
    }

    @Test void listsThePageOfDownloadLinksOfAnOrder() throws Exception {
        UUID id = randomUUID();
        when(orders.downloads(id, 1, 20)).thenReturn(List.of(Download.builder().token("abc").productName("Zine").fileName("z.zip").build()));
        mvc.perform(get("/v1/orders/" + id + "/downloads")).andExpect(status().isOk()).andExpect(jsonPath("$[0].url").value("/v1/downloads/abc"))
                .andExpect(jsonPath("$[0].used").value(false));
        mvc.perform(get("/v1/orders/" + id + "/downloads").param("pageSize", "501")).andExpect(status().isBadRequest());
        when(orders.downloads(id, 2, 20)).thenThrow(new NotFoundException("Order " + id + " does not exist."));
        mvc.perform(get("/v1/orders/" + id + "/downloads").param("page", "2")).andExpect(status().isNotFound());
    }
}
