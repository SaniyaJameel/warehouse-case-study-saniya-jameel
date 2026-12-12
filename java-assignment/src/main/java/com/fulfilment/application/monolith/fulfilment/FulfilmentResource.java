package com.fulfilment.application.monolith.fulfilment;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import java.util.List;

@Path("fulfilment")
@ApplicationScoped
@Produces("application/json")
@Consumes("application/json")
public class FulfilmentResource {

  @Inject FulfilmentService fulfilmentService;

  /** Lists all assignments, or only those of one store when {@code storeId} is given. */
  @GET
  public List<FulfilmentAssignment> list(@QueryParam("storeId") Long storeId) {
    return storeId == null
        ? FulfilmentAssignment.listAll()
        : FulfilmentAssignment.list("storeId", storeId);
  }

  @POST
  public Response assign(FulfilmentAssignment request) {
    if (request == null || request.id != null) {
      throw new WebApplicationException("A request body without id is required.", 400);
    }
    return Response.status(201).entity(fulfilmentService.assign(request)).build();
  }

  @DELETE
  @Path("{id}")
  @Transactional
  public Response remove(Long id) {
    if (!FulfilmentAssignment.deleteById(id)) {
      throw new WebApplicationException("Assignment with id of " + id + " does not exist.", 404);
    }
    return Response.status(204).build();
  }
}
