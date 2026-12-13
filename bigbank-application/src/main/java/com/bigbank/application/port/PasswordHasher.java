package com.bigbank.application.port;

public interface PasswordHasher {

    String hash(String senhaEmTextoPuro);

    boolean matches(String senhaEmTextoPuro, String hash);
}
