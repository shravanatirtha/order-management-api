package com.example.orderapi.common;

public class InvalidOrderStateException extends RuntimeException {
	public InvalidOrderStateException(String message) {
		super(message);
	}
}
