package com.example.orderapi;

import org.springframework.boot.SpringApplication;

public class TestOrdermgmtApplication {

	public static void main(String[] args) {
		SpringApplication.from(OrdermgmtApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
