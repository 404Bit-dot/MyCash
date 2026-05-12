package com.mycash;

import org.mybatis.spring.annotation.MapperScan;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import com.mycash.config.JwtProperties;

@MapperScan("com.mycash.modules")
@SpringBootApplication
@EnableConfigurationProperties(JwtProperties.class)
public class MycashApplication {

    public static void main(String[] args) {
        SpringApplication.run(MycashApplication.class, args);
    }
}
