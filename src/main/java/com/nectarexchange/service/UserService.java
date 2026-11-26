package com.nectarexchange.service;

import com.nectarexchange.model.AppUser;
import com.nectarexchange.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

@Service
public class UserService implements UserDetailsService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        AppUser appUser = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + email));
        return User.withUsername(appUser.getEmail())
                .password(appUser.getPasswordHash() != null ? appUser.getPasswordHash() : "")
                .roles("TRADER")
                .build();
    }

    @Transactional
    public AppUser registerLocalUser(String email, String fullName, String rawPassword) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }
        AppUser user = new AppUser(email.trim().toLowerCase(), fullName.trim(),
                passwordEncoder.encode(rawPassword), "LOCAL");
        return userRepository.save(user);
    }

    @Transactional
    public AppUser findOrCreateGoogleUser(String email, String fullName) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseGet(() -> userRepository.save(
                        new AppUser(email.trim().toLowerCase(),
                                fullName != null ? fullName : email,
                                null, "GOOGLE")));
    }

    public AppUser getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated()) return null;

        String email = null;
        if (auth.getPrincipal() instanceof OAuth2User oauth2User) {
            email = oauth2User.getAttribute("email");
        } else if (auth.getPrincipal() instanceof UserDetails userDetails) {
            email = userDetails.getUsername();
        }
        if (email == null) return null;
        return userRepository.findByEmailIgnoreCase(email).orElse(null);
    }

    @Transactional
    public AppUser resetVirtualBalance(AppUser user) {
        user.setVirtualBalanceInr(new BigDecimal("50000.00"));
        return userRepository.save(user);
    }
}