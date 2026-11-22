package com.mafoaka.store;

import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@Controller
class AuthController {
    private final Accounts accounts;
    private final Layout layout;

    AuthController(Accounts accounts, Layout layout) { this.accounts = accounts; this.layout = layout; }

    @GetMapping("/login")
    String login(Model m, HttpSession s, Principal p) { layout.fill(m, s, p); return "login"; }

    @GetMapping("/register")
    String registerForm(Model m, HttpSession s, Principal p) { layout.fill(m, s, p); return "register"; }

    @PostMapping("/register")
    String register(@RequestParam String email, @RequestParam String name, @RequestParam String password, Model m, HttpSession s, Principal p) {
        try {
            accounts.register(email, name, password, Role.USER);
            return "redirect:/login?registered";
        } catch (IllegalArgumentException e) {
            layout.fill(m, s, p);
            m.addAttribute("error", e.getMessage());
            m.addAttribute("email", email);
            m.addAttribute("name", name);
            return "register";
        }
    }
}
