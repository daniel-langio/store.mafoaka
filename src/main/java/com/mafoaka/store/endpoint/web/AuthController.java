package com.mafoaka.store.endpoint.web;

import com.mafoaka.store.endpoint.rest.model.user.CreateUser;
import com.mafoaka.store.endpoint.rest.validator.user.CreateUserValidator;
import com.mafoaka.store.exception.BadRequestException;
import com.mafoaka.store.model.user.Role;
import com.mafoaka.store.service.user.UserService;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
class AuthController {
    private final UserService users;
    private final CreateUserValidator validator;
    private final Layout layout;

    AuthController(UserService users, CreateUserValidator validator, Layout layout) { this.users = users; this.validator = validator; this.layout = layout; }

    @GetMapping("/login")
    String login(Model m, HttpSession s, Principal p) { layout.fill(m, s, p); return "login"; }

    @GetMapping("/register")
    String registerForm(Model m, HttpSession s, Principal p) { layout.fill(m, s, p); return "register"; }

    @PostMapping("/register")
    String register(@RequestParam String email, @RequestParam String name, @RequestParam String password, Model m, HttpSession s, Principal p) {
        try {
            validator.validate(new CreateUser(email, name, password));
            users.register(email, name, password, Role.USER);
            return "redirect:/login?registered";
        } catch (BadRequestException e) {
            layout.fill(m, s, p);
            m.addAttribute("error", e.getMessage());
            m.addAttribute("email", email);
            m.addAttribute("name", name);
            return "register";
        }
    }
}
