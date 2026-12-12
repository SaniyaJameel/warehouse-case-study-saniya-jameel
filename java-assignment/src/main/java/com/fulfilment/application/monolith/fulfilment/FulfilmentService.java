package com.fulfilment.application.monolith.fulfilment;

import com.fulfilment.application.monolith.products.ProductRepository;
import com.fulfilment.application.monolith.stores.Store;
import com.fulfilment.application.monolith.warehouses.domain.ports.WarehouseStore;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.WebApplicationException;
import java.util.List;
import org.jboss.logging.Logger;

@ApplicationScoped
public class FulfilmentService {

  static final int MAX_WAREHOUSES_PER_PRODUCT_PER_STORE = 2;
  static final int MAX_WAREHOUSES_PER_STORE = 3;
  static final int MAX_PRODUCTS_PER_WAREHOUSE = 5;

  private static final Logger LOGGER = Logger.getLogger(FulfilmentService.class);

  @Inject ProductRepository productRepository;
  @Inject WarehouseStore warehouseStore;

  @Transactional
  public FulfilmentAssignment assign(FulfilmentAssignment request) {
    Long storeId = request.storeId;
    Long productId = request.productId;
    String warehouseCode = request.warehouseBusinessUnitCode;

    if (storeId == null || productId == null || warehouseCode == null) {
      throw new WebApplicationException(
          "storeId, productId and warehouseBusinessUnitCode are required.", 400);
    }
    requireExists(Store.findById(storeId), "Store " + storeId);
    requireExists(productRepository.findById(productId), "Product " + productId);
    requireExists(warehouseStore.findByBusinessUnitCode(warehouseCode), "Warehouse " + warehouseCode);

    // The rules cap a store at 3 warehouses x 5 products, so this list has at most 15 rows.
    List<FulfilmentAssignment> storeAssignments = FulfilmentAssignment.list("storeId", storeId);

    boolean alreadyAssigned =
        storeAssignments.stream()
            .anyMatch(a -> a.productId.equals(productId) && isWarehouse(a, warehouseCode));
    if (alreadyAssigned) {
      throw new WebApplicationException("This assignment already exists.", 409);
    }

    // Rule 1: a product is fulfilled by at most 2 warehouses per store
    long warehousesForProduct =
        storeAssignments.stream().filter(a -> a.productId.equals(productId)).count();
    if (warehousesForProduct >= MAX_WAREHOUSES_PER_PRODUCT_PER_STORE) {
      throw ruleViolation(
          "Product %d is already fulfilled by %d warehouses for store %d.",
          productId, MAX_WAREHOUSES_PER_PRODUCT_PER_STORE, storeId);
    }

    // Rule 2: a store is fulfilled by at most 3 different warehouses
    long otherWarehousesOfStore =
        storeAssignments.stream()
            .filter(a -> !isWarehouse(a, warehouseCode))
            .map(a -> a.warehouseBusinessUnitCode)
            .distinct()
            .count();
    if (otherWarehousesOfStore >= MAX_WAREHOUSES_PER_STORE) {
      throw ruleViolation(
          "Store %d is already fulfilled by %d warehouses.", storeId, MAX_WAREHOUSES_PER_STORE);
    }

    // Rule 3: a warehouse stores at most 5 different products (counted across all stores)
    long otherProductsOfWarehouse =
        FulfilmentAssignment.find(
                "select count(distinct a.productId) from FulfilmentAssignment a"
                    + " where a.warehouseBusinessUnitCode = ?1 and a.productId <> ?2",
                warehouseCode,
                productId)
            .project(Long.class)
            .firstResult();
    if (otherProductsOfWarehouse >= MAX_PRODUCTS_PER_WAREHOUSE) {
      throw ruleViolation(
          "Warehouse %s already stores %d types of products.",
          warehouseCode, MAX_PRODUCTS_PER_WAREHOUSE);
    }

    var assignment = new FulfilmentAssignment();
    assignment.storeId = storeId;
    assignment.productId = productId;
    assignment.warehouseBusinessUnitCode = warehouseCode;
    assignment.persist();

    LOGGER.infof(
        "Warehouse %s now fulfils product %d for store %d", warehouseCode, productId, storeId);
    return assignment;
  }

  private static boolean isWarehouse(FulfilmentAssignment assignment, String warehouseCode) {
    return assignment.warehouseBusinessUnitCode.equals(warehouseCode);
  }

  private static void requireExists(Object entity, String description) {
    if (entity == null) {
      throw new WebApplicationException(description + " does not exist.", 404);
    }
  }

  private static WebApplicationException ruleViolation(String message, Object... args) {
    return new WebApplicationException(String.format(message, args), 400);
  }
}
