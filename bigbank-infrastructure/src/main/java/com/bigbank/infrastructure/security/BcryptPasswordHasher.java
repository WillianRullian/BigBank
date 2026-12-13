package com.bigbank.infrastructure.security;

import com.bigbank.application.port.PasswordHasher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class BcryptPasswordHasher implements PasswordHasher {

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(12);

    @Override
    public String hash(String senhaEmTextoPuro) {
        return passwordEncoder.encode(senhaEmTextoPuro);
    }

    @Override
    public boolean matches(String senhaEmTextoPuro, String hash) {
        return passwordEncoder.matches(senhaEmTextoPuro, hash);
    }
}
