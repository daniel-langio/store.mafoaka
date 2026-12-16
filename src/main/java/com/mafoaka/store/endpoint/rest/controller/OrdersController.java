package com.mafoaka.store.endpoint.rest.controller;

import com.mafoaka.store.endpoint.CurrentUser;
import com.mafoaka.store.endpoint.SessionCart;
import com.mafoaka.store.endpoint.rest.mapper.OrderMapper;
import com.mafoaka.store.endpoint.rest.model.order.CreateOrder;
import com.mafoaka.store.endpoint.rest.model.order.Download;
import com.mafoaka.store.endpoint.rest.model.order.Order;
import com.mafoaka.store.endpoint.rest.validator.PageValidator;
import com.mafoaka.store.endpoint.rest.validator.order.CreateOrderValidator;
import com.mafoaka.store.model.user.AppUser;
import com.mafoaka.store.service.order.OrderService;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/orders")
public class OrdersController {
    private final OrderService orders;
    private final OrderMapper mapper;
    private final CreateOrderValidator validator;
    private final PageValidator pageValidator;
    private final CurrentUser currentUser;
    private final SessionCart sessionCart;

    public OrdersController(OrderService orders, OrderMapper mapper, CreateOrderValidator validator, PageValidator pageValidator, CurrentUser currentUser, SessionCart sessionCart) {
        this.orders = orders; this.mapper = mapper; this.validator = validator; this.pageValidator = pageValidator; this.currentUser = currentUser; this.sessionCart = sessionCart;
    }

    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    public Order createOrder(@RequestBody(required = false) CreateOrder order, HttpSession session, Principal principal) {
        validator.validate(order);
        return mapper.toRest(orders.checkout(sessionCart.of(session), currentUser.find(principal).map(AppUser::id).orElse(null), order.name(), order.email()));
    }

    @GetMapping("/{orderId}")
    public Order getOrderById(@PathVariable UUID orderId) { return mapper.toRest(orders.findById(orderId)); }

    @GetMapping("/{orderId}/downloads")
    public List<Download> listOrderDownloads(@PathVariable UUID orderId, @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int pageSize) {
        pageValidator.validate(page, pageSize);
        return orders.downloads(orderId, page, pageSize).stream().map(mapper::toRest).toList();
    }
}
