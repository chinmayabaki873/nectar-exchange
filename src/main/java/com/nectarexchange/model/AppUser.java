package com.nectarexchange.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "app_users")
public class AppUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String email;

    private String fullName;
    private String passwordHash;
    private String authProvider; // "LOCAL" or "GOOGLE"

    @Column(nullable = false, precision = 18, scale = 2)
    private BigDecimal virtualBalanceInr = new BigDecimal("50000.00");

    private Instant createdAt = Instant.now();

    public AppUser() {}

    public AppUser(String email, String fullName, String passwordHash, String authProvider) {
        this.email = email;
        this.fullName = fullName;
        this.passwordHash = passwordHash;
        this.authProvider = authProvider;
        this.virtualBalanceInr = new BigDecimal("50000.00");
    }

    public Long getId() { return id; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public String getAuthProvider() { return authProvider; }
    public void setAuthProvider(String authProvider) { this.authProvider = authProvider; }
    public BigDecimal getVirtualBalanceInr() { return virtualBalanceInr; }
    public void setVirtualBalanceInr(BigDecimal virtualBalanceInr) { this.virtualBalanceInr = virtualBalanceInr; }
    public Instant getCreatedAt() { return createdAt; }
}