package com.tigtech.misslaura;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MissLauraApplication {

	public static void main(String[] args) {
		SpringApplication.run(MissLauraApplication.class, args);
	}
}
