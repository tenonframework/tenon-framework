package com.example.bench.realworld.sb4;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the Spring Boot 4 real-world benchmark application.
 *
 * @author Tang
 */
@SpringBootApplication
@MapperScan("com.example.bench.realworld.sb4.mapper")
public final class RealworldSpringboot4App {

    private RealworldSpringboot4App() {
    }

    /**
     * Seeds H2 then boots Spring Boot.
     * @param args command-line arguments
     * @throws Exception on database error
     */
    public static void main(String[] args) throws Exception {
        DbSeed.init();
        SpringApplication.run(RealworldSpringboot4App.class, args);
    }
}
