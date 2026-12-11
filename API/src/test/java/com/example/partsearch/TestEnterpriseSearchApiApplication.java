package com.example.partsearch;

import org.springframework.boot.SpringApplication;

public class TestEnterpriseSearchApiApplication {

	public static void main(String[] args) {
		SpringApplication.from(EnterpriseSearchApiApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
