package com.webox;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.webox.**.dao")
public class WeboxApplication {
    public static void main(String[] args) {
        SpringApplication.run(WeboxApplication.class, args);
    }
}
