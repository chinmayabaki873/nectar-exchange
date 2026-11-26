package com.nectarexchange.config;

import com.nectarexchange.service.UserService;
import com.nectarexchange.ui.LoginView;
import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, UserService userService) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/nectar-delta.css", "/*.css").permitAll()
        );

        http.oauth2Login(oauth2 -> oauth2
                .loginPage("/login")
                .successHandler((request, response, authentication) -> {
                    if (authentication.getPrincipal() instanceof OAuth2User oauth2User) {
                        String email = oauth2User.getAttribute("email");
                        String name = oauth2User.getAttribute("name");
                        if (email != null) {
                            userService.findOrCreateGoogleUser(email, name);
                        }
                    }
                    response.sendRedirect("/markets");
                })
        );

        return http.with(VaadinSecurityConfigurer.vaadin(), configurer -> {
            configurer.loginView(LoginView.class);
        }).build();
    }
}