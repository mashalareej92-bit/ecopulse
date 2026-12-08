package com.ecopulse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Entry point of the EcoPulse REST API.
 * Run this class to start the server on port 8080.
 * @EnableScheduling runs the @Scheduled jobs: air/AirIngestJob and simulator/SensorSimulator (water).
 */
@SpringBootApplication
@EnableScheduling
public class EcoPulseApplication {

    public static void main(String[] args) {
        SpringApplication.run(EcoPulseApplication.class, args);
    }
}
