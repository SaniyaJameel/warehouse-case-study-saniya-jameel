package com.fulfilment.application.monolith.warehouses.domain.usecases;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fulfilment.application.monolith.warehouses.domain.exceptions.WarehouseValidationException;
import com.fulfilment.application.monolith.warehouses.domain.models.Warehouse;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

public class ArchiveWarehouseUseCaseTest {

  private final InMemoryWarehouseStore store = new InMemoryWarehouseStore();
  private final ArchiveWarehouseUseCase useCase = new ArchiveWarehouseUseCase(store);

  @Test
  public void archivingKeepsTheRecordButHidesItFromActiveQueries() {
    Warehouse warehouse = store.given("MWH.001", "ZWOLLE-001", 30, 10);

    useCase.archive(warehouse);

    assertNotNull(warehouse.archivedAt);
    assertEquals(1, store.warehouses.size(), "the record is kept as history");
    assertTrue(store.getAll().isEmpty());
    assertNull(store.findByBusinessUnitCode("MWH.001"));
  }

  @Test
  public void rejectsWarehouseThatIsAlreadyArchived() {
    Warehouse warehouse = store.given("MWH.001", "ZWOLLE-001", 30, 10);
    LocalDateTime firstArchival = LocalDateTime.now().minusDays(1);
    warehouse.archivedAt = firstArchival;

    assertThrows(WarehouseValidationException.class, () -> useCase.archive(warehouse));

    assertEquals(firstArchival, warehouse.archivedAt, "original archive date is preserved");
  }
}
