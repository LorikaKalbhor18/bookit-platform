package com.bookit.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the auth service.
 *
 * <p>{@code @SpringBootApplication} turns on component scanning for this package and
 * everything below it ({@code com.bookit.auth.*}), plus auto-configuration, so the
 * datasource, JPA, Flyway and Actuator are set up from application.yml.
 */
@SpringBootApplication
public class AuthServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }
}
