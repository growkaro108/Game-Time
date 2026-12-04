package com.gametime.Backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class BackendApplication {

	public static void main(String[] args) {
		System.out.println("Game Time Backend starting...");
		SpringApplication.run(BackendApplication.class, args);
		System.out.println("Game Time Backend started successfully....");
	}

}
