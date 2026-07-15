package com.recordiq.service.connector;

import com.recordiq.domain.enums.ConnectorType;
import com.recordiq.exception.ConnectorException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Looks up the right {@link DataConnector} implementation by {@link ConnectorType}.
 * Spring injects every DataConnector bean here automatically - adding a new
 * connector type (Kobo, CommCare, ...) is just implementing the interface and
 * annotating it @Component; no registry code changes needed.
 */
@Component
public class ConnectorRegistry {

    private final Map<ConnectorType, DataConnector> byType;

    public ConnectorRegistry(List<DataConnector> connectors) {
        this.byType = connectors.stream()
                .collect(Collectors.toMap(DataConnector::getType, Function.identity()));
    }

    public DataConnector get(ConnectorType type) {
        DataConnector connector = byType.get(type);
        if (connector == null) {
            throw new ConnectorException("No connector implementation registered for type " + type);
        }
        return connector;
    }
}