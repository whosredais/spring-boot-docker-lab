package com.example.demo;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HelloController {
    @GetMapping("/hello")
    public String hello() {
        return "Bonjour depuis Spring Boot!";
    }

    @GetMapping("/greet")
    public String greet(@Value("${GREETING:Bonjour}") String greeting) {
        return greeting + " depuis Spring Boot!";
    }
}
