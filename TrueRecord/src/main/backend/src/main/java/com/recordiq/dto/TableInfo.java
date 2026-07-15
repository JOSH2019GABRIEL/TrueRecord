package com.recordiq.dto;

import java.util.List;

public record TableInfo(String schema, String name, List<TableColumn> columns, String suggestedQuery) {
}