package com.recordiq.controller;

import com.recordiq.dto.ListTablesRequest;
import com.recordiq.dto.TableInfo;
import com.recordiq.service.connector.database.DatabaseConnector;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/connectors/database")
public class DatabaseIntrospectionController {

    private final DatabaseConnector databaseConnector;

    public DatabaseIntrospectionController(DatabaseConnector databaseConnector) {
        this.databaseConnector = databaseConnector;
    }

    @PostMapping("/tables")
    @PreAuthorize("hasAnyRole('ADMIN','DATA_MANAGER')")
    public List<TableInfo> listTables(@RequestBody ListTablesRequest request) {
        return databaseConnector.listTables(request.jdbcUrl(), request.driverClassName(), request.username(), request.password());
    }
}