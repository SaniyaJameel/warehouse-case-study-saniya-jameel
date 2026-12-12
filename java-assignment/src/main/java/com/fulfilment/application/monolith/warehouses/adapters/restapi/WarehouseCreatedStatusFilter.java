package com.fulfilment.application.monolith.warehouses.adapters.restapi;

import com.warehouse.api.WarehouseResource;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import jakarta.ws.rs.container.ContainerResponseFilter;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.Response.Status;
import jakarta.ws.rs.ext.Provider;

/**
 * The OpenAPI contract says creating a warehouse answers 201, but the generated interface returns
 * the bean directly (which means 200) and cannot be edited. This filter applies the contract's
 * status code to that one operation.
 */
@Provider
public class WarehouseCreatedStatusFilter implements ContainerResponseFilter {

  private static final String CREATE_METHOD = "createANewWarehouseUnit";

  @Context ResourceInfo resourceInfo;

  @Override
  public void filter(ContainerRequestContext request, ContainerResponseContext response) {
    var resourceClass = resourceInfo.getResourceClass();
    var resourceMethod = resourceInfo.getResourceMethod();

    if (resourceClass != null
        && resourceMethod != null
        && WarehouseResource.class.isAssignableFrom(resourceClass)
        && CREATE_METHOD.equals(resourceMethod.getName())
        && response.getStatus() == Status.OK.getStatusCode()) {
      response.setStatus(Status.CREATED.getStatusCode());
    }
  }
}
