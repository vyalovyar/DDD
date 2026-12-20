package com.fastfood.network;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class FastFoodNetworkApplication {

    public static void main(String[] args) {
        SpringApplication.run(FastFoodNetworkApplication.class, args);
    }
}
