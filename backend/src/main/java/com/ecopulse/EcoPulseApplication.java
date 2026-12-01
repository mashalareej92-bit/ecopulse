package com.ecopulse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the EcoPulse REST API.
 * Run this class to start the server on port 8080.
 */
@SpringBootApplication
public class EcoPulseApplication {

    public static void main(String[] args) {
        SpringApplication.run(EcoPulseApplication.class, args);
    }
}
