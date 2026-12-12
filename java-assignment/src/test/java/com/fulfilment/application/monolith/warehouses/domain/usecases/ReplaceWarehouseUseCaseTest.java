package com.fulfilment.application.monolith.warehouses.domain.usecases;

import static com.fulfilment.application.monolith.warehouses.domain.usecases.InMemoryWarehouseStore.warehouse;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fulfilment.application.monolith.location.LocationGateway;
import com.fulfilment.application.monolith.warehouses.domain.exceptions.WarehouseNotFoundException;
import com.fulfilment.application.monolith.warehouses.domain.exceptions.WarehouseValidationException;
import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse;
import org.junit.jupiter.api.Test;

/** TILBURG-001 allows a single warehouse with a capacity of at most 40. */
public class ReplaceWarehouseUseCaseTest {

  private final InMemoryWarehouseStore store = new InMemoryWarehouseStore();
  private final ReplaceWarehouseUseCase useCase =
      new ReplaceWarehouseUseCase(
          store,
          new ArchiveWarehouseUseCase(store),
          new CreateWarehouseUseCase(store, new LocationGateway()));

  @Test
  public void replacesWarehouseInTheSameLocation() {
    Warehouse old = store.given("MWH.023", "TILBURG-001", 30, 27);
    Warehouse replacement = warehouse("MWH.023", "TILBURG-001", 40, 27);

    useCase.replace(replacement);

    assertNotNull(old.archivedAt, "previous warehouse is archived");
    assertNull(replacement.archivedAt);
    assertNotEquals(old.id, replacement.id);
    assertEquals(replacement.id, store.findByBusinessUnitCode("MWH.023").id);
    assertEquals(2, store.warehouses.size(), "history keeps both records");
  }

  @Test
  public void replacesWarehouseIntoAnotherLocation() {
    store.given("MWH.023", "TILBURG-001", 30, 27);

    useCase.replace(warehouse("MWH.023", "HELMOND-001", 45, 27));

    assertEquals("HELMOND-001", store.findByBusinessUnitCode("MWH.023").location);
  }

  @Test
  public void rejectsUnknownBusinessUnitCode() {
    assertThrows(
        WarehouseNotFoundException.class,
        () -> useCase.replace(warehouse("MWH.404", "TILBURG-001", 40, 0)));
  }

  @Test
  public void rejectsCapacityThatCannotHoldCurrentStock() {
    Warehouse old = store.given("MWH.023", "TILBURG-001", 30, 27);

    assertThrows(
        WarehouseValidationException.class,
        () -> useCase.replace(warehouse("MWH.023", "TILBURG-001", 20, 27)));
    assertThrows(
        WarehouseValidationException.class,
        () -> useCase.replace(warehouse("MWH.023", "TILBURG-001", null, 27)));

    assertNull(old.archivedAt, "current warehouse stays active");
  }

  @Test
  public void rejectsStockThatDoesNotMatchCurrentStock() {
    Warehouse old = store.given("MWH.023", "TILBURG-001", 30, 27);

    assertThrows(
        WarehouseValidationException.class,
        () -> useCase.replace(warehouse("MWH.023", "TILBURG-001", 40, 10)));
    assertThrows(
        WarehouseValidationException.class,
        () -> useCase.replace(warehouse("MWH.023", "TILBURG-001", 40, null)));

    assertNull(old.archivedAt, "current warehouse stays active");
  }

  @Test
  public void appliesCreationRulesToTheNewWarehouse() {
    store.given("MWH.023", "TILBURG-001", 30, 27);

    // 41 is above the maximum capacity of TILBURG-001
    assertThrows(
        WarehouseValidationException.class,
        () -> useCase.replace(warehouse("MWH.023", "TILBURG-001", 41, 27)));
    // In production the surrounding transaction rolls the archiving back; that is covered by
    // WarehouseEndpointTest.failedReplacementKeepsCurrentWarehouseActive.
  }
}
