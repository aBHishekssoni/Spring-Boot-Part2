
package com.example.blog.config;

import com.example.blog.service.CustomUserDetailsService;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SecurityConfig {

    private final CustomUserDetailsService userDetailsService;

    public SecurityConfig(CustomUserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider =
                new DaoAuthenticationProvider(userDetailsService);

        provider.setPasswordEncoder(passwordEncoder());

        return provider;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http)
            throws Exception {

        http
                .authenticationProvider(authenticationProvider())

                .authorizeHttpRequests(auth -> auth

                        // 1. Public pages and static resources
                        .requestMatchers(
                                "/",
                                "/login",
                                "/register",
                                "/css/**"

                        ).permitAll()

                        // 2. Anyone can read posts
                        .requestMatchers(HttpMethod.GET,
                                "/posts/**",
                                "/api/posts",
                                "/api/posts/**"
                        ).permitAll()

                        // 3. Anyone can read comments
                        .requestMatchers(HttpMethod.GET,
                                "/api/comments/**"
                        ).permitAll()

                        // 4. Anyone can create comments
                        .requestMatchers(HttpMethod.POST,
                                "/posts/*/comments",
                                "/api/posts/*/comments"
                        ).permitAll()

                        // 5. Only authors and admins can create posts
                        .requestMatchers(
                                "/newpost",
                                "/api/create"
                        ).hasAnyRole("AUTHOR", "ADMIN")

                        .requestMatchers(HttpMethod.POST,
                                "/api/posts"
                        ).hasAnyRole("AUTHOR", "ADMIN")

                        // 6. Only authors and admins can edit posts
                        .requestMatchers(
                                "/edit/**",
                                "/api/update/**"
                        ).hasAnyRole("AUTHOR", "ADMIN")

                        .requestMatchers(HttpMethod.PUT,
                                "/api/posts/**"
                        ).hasAnyRole("AUTHOR", "ADMIN")

                        // 7. Only authors and admins can delete posts
                        .requestMatchers(
                                "/delete/**",
                                "/api/delete/**"
                        ).hasAnyRole("AUTHOR", "ADMIN")

                        .requestMatchers(HttpMethod.DELETE,
                                "/api/posts/**"
                        ).hasAnyRole("AUTHOR", "ADMIN")

                        // 8. Only authors and admins can edit or delete comments
                        .requestMatchers(
                                "/comments/**",
                                "/api/comments/**"
                        ).hasAnyRole("AUTHOR", "ADMIN")

                        // 9. Everything else requires login
                        .anyRequest().authenticated()
                )

                .formLogin(form -> form
                        .loginPage("/login")
                        .loginProcessingUrl("/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .defaultSuccessUrl("/", true)
                        .failureUrl("/login?error")
                        .permitAll()
                )

                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/login?logout")
                        .permitAll()
                );

        return http.build();
    }
}
