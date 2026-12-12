package com.fulfilment.application.monolith.common;

import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.LinkedHashMap;
import java.util.Map;
import org.hibernate.exception.ConstraintViolationException;
import org.jboss.logging.Logger;

/**
 * Single fallback error handler for all endpoints (it replaces the two identical mappers that
 * were nested in ProductResource and StoreResource). Client errors are logged as a one-line
 * warning; only unexpected failures are logged with their stack trace.
 *
 * <p>A database constraint violation (for example a duplicate store name, which only surfaces
 * when the transaction commits) is a conflict caused by the request, so it is answered with 409
 * and without the SQL details.
 */
@Provider
public class GlobalExceptionMapper implements ExceptionMapper<Exception> {

  private static final Logger LOGGER = Logger.getLogger(GlobalExceptionMapper.class);

  @Override
  public Response toResponse(Exception exception) {
    int code = 500;
    String message = exception.getMessage();
    if (exception instanceof WebApplicationException webApplicationException) {
      code = webApplicationException.getResponse().getStatus();
    } else if (isConstraintViolation(exception)) {
      code = 409;
      message = "The request conflicts with existing data.";
    }

    if (code >= 500) {
      LOGGER.error("Failed to handle request", exception);
    } else {
      LOGGER.warnf("Request rejected (%d): %s", code, message);
    }

    Map<String, Object> body = new LinkedHashMap<>();
    body.put("exceptionType", exception.getClass().getName());
    body.put("code", code);
    if (message != null) {
      body.put("error", message);
    }

    return Response.status(code).type(MediaType.APPLICATION_JSON).entity(body).build();
  }

  private static boolean isConstraintViolation(Throwable throwable) {
    for (Throwable cause = throwable; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException) {
        return true;
      }
    }
    return false;
  }
}
