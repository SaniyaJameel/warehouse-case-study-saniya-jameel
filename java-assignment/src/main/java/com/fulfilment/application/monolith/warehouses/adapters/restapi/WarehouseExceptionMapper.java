package com.fulfilment.application.monolith.warehouses.adapters.restapi;

import com.fulfilment.application.monolith.warehouses.domain.exceptions.WarehouseException;
import com.fulfilment.application.monolith.warehouses.domain.exceptions.WarehouseNotFoundException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.Map;
import org.jboss.logging.Logger;

/** Translates warehouse domain errors into the 404 / 400 responses of the OpenAPI contract. */
@Provider
public class WarehouseExceptionMapper implements ExceptionMapper<WarehouseException> {

  private static final Logger LOGGER = Logger.getLogger(WarehouseExceptionMapper.class);

  @Override
  public Response toResponse(WarehouseException exception) {
    int code = exception instanceof WarehouseNotFoundException ? 404 : 400;
    LOGGER.warnf("Warehouse request rejected (%d): %s", code, exception.getMessage());

    return Response.status(code)
        .type(MediaType.APPLICATION_JSON)
        .entity(Map.of("code", code, "error", exception.getMessage()))
        .build();
  }
}
