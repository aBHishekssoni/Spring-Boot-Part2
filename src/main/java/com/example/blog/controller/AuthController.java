package com.example.blog.controller;

import com.example.blog.dto.RegisterFormDto;
import com.example.blog.entity.User;
import com.example.blog.entity.UserRole;
import com.example.blog.repository.UserRepository;

import jakarta.validation.Valid;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AuthController(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder) {

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @GetMapping("/login")
    public String login() {
        return "login";
    }

    @GetMapping("/register")
    public String showRegisterForm(Model model) {
        model.addAttribute("registerForm", new RegisterFormDto());
        return "register";
    }

    @PostMapping("/register")
    public String register(
            @Valid @ModelAttribute("registerForm") RegisterFormDto form,
            BindingResult bindingResult) {

        if (userRepository.existsByEmailIgnoreCase(form.getEmail())) {
            bindingResult.rejectValue(
                    "email",
                    "duplicate",
                    "An account with this email already exists"
            );
        }

        if (bindingResult.hasErrors()) {
            return "register";
        }

        User user = new User();

        user.setName(form.getName().trim());
        user.setEmail(form.getEmail().trim().toLowerCase());
        user.setPassword(passwordEncoder.encode(form.getPassword()));

        // Public registration always creates an author.
        user.setRole(UserRole.ROLE_AUTHOR);

        userRepository.save(user);

        return "redirect:/login?registered";
    }
}