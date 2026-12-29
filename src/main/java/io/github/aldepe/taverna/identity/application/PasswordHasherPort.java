package io.github.aldepe.taverna.identity.application;

public interface PasswordHasherPort {

    String hash(String password);

    boolean matches(String password, String hash);
}
