package com.capsule.returnrefund;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Application entry point.
 *
 * The @SpringBootApplication annotation does three things for us:
 *  1. Marks this as a configuration class.
 *  2. Enables Spring Boot auto-configuration (web server, JPA, etc.).
 *  3. Tells Spring to scan this package (and sub-packages) for components.
 *
 * Run this class (or `mvn spring-boot:run`) to start the backend on port 8080.
 */
@SpringBootApplication
public class ReturnRefundApplication {

    public static void main(String[] args) {
        SpringApplication.run(ReturnRefundApplication.class, args);
    }
}
