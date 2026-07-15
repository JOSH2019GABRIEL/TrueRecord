package com.recordiq.dto;

public record ListTablesRequest(String jdbcUrl, String driverClassName, String username, String password) {
}