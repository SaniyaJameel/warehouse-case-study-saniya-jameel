package com.fulfilment.application.monolith.warehouses.adapters.restapi;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.hasItems;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.CoreMatchers.notNullValue;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.Test;

/**
 * End-to-end tests through HTTP and the database. The seed warehouses (MWH.001, MWH.012, MWH.023)
 * are never modified here; every test creates its own warehouse in a location no other test uses,
 * so the tests do not depend on execution order.
 */
@QuarkusTest
public class WarehouseEndpointTest {

  private static final String PATH = "warehouse";

  @Test
  public void listsSeedWarehouses() {
    given()
        .when()
        .get(PATH)
        .then()
        .statusCode(200)
        .body("businessUnitCode", hasItems("MWH.001", "MWH.012", "MWH.023"));
  }

  @Test
  public void getsWarehouseById() {
    given()
        .when()
        .get(PATH + "/2")
        .then()
        .statusCode(200)
        .body("id", equalTo("2"))
        .body("businessUnitCode", equalTo("MWH.012"))
        .body("location", equalTo("AMSTERDAM-001"))
        .body("capacity", equalTo(50))
        .body("stock", equalTo(5));
  }

  @Test
  public void returns404ForUnknownOrMalformedId() {
    given().when().get(PATH + "/9999").then().statusCode(404).body("code", equalTo(404));
    given().when().get(PATH + "/not-a-number").then().statusCode(404);
    given().when().delete(PATH + "/9999").then().statusCode(404);
  }

  @Test
  public void createsWarehouse() {
    String id =
        create("MWH.T10", "EINDHOVEN-001", 30, 10)
            .statusCode(201)
            .body("id", notNullValue())
            .body("businessUnitCode", equalTo("MWH.T10"))
            .extract()
            .path("id");

    given().when().get(PATH + "/" + id).then().statusCode(200).body("capacity", equalTo(30));
  }

  @Test
  public void rejectsInvalidWarehouses() {
    // business unit code of an active warehouse
    create("MWH.012", "AMSTERDAM-002", 10, 0)
        .statusCode(400)
        .body("error", containsString("already exists"));
    // unknown location
    create("MWH.T20", "NOWHERE-001", 10, 0)
        .statusCode(400)
        .body("error", containsString("not a valid location"));
    // TILBURG-001 allows one warehouse and MWH.023 is already there
    create("MWH.T21", "TILBURG-001", 5, 0)
        .statusCode(400)
        .body("error", containsString("maximum"));
    // AMSTERDAM-002 has a maximum capacity of 75
    create("MWH.T22", "AMSTERDAM-002", 80, 0)
        .statusCode(400)
        .body("error", containsString("does not fit"));
    // stock above capacity
    create("MWH.T23", "AMSTERDAM-002", 10, 11)
        .statusCode(400)
        .body("error", containsString("exceeds capacity"));
    // missing fields
    given().contentType(ContentType.JSON).body("{}").when().post(PATH).then().statusCode(400);
  }

  @Test
  public void archivedWarehouseDisappearsFromTheApi() {
    String id = create("MWH.T30", "VETSBY-001", 50, 5).statusCode(201).extract().path("id");

    given().when().delete(PATH + "/" + id).then().statusCode(204);

    given().when().get(PATH + "/" + id).then().statusCode(404);
    given().when().get(PATH).then().statusCode(200).body(not(containsString("MWH.T30")));
    // archiving twice is not possible
    given().when().delete(PATH + "/" + id).then().statusCode(404);
    // the business unit code and the location slot are free again
    create("MWH.T30", "VETSBY-001", 50, 5).statusCode(201);
  }

  @Test
  public void replacesWarehouse() {
    String oldId = create("MWH.T40", "HELMOND-001", 30, 20).statusCode(201).extract().path("id");

    String newId =
        replace("MWH.T40", "HELMOND-001", 45, 20)
            .statusCode(200)
            .body("businessUnitCode", equalTo("MWH.T40"))
            .body("capacity", equalTo(45))
            .extract()
            .path("id");

    given().when().get(PATH + "/" + oldId).then().statusCode(404);
    given().when().get(PATH + "/" + newId).then().statusCode(200);
  }

  @Test
  public void rejectsInvalidReplacements() {
    create("MWH.T50", "ZWOLLE-002", 30, 20).statusCode(201);

    replace("MWH.404", "ZWOLLE-002", 30, 20).statusCode(404);
    replace("MWH.T50", "ZWOLLE-002", 10, 20)
        .statusCode(400)
        .body("error", containsString("accommodate"));
    replace("MWH.T50", "ZWOLLE-002", 30, 25)
        .statusCode(400)
        .body("error", containsString("must match"));
  }

  @Test
  public void failedReplacementKeepsCurrentWarehouseActive() {
    String id = create("MWH.T60", "AMSTERDAM-002", 30, 20).statusCode(201).extract().path("id");

    // Passes the replacement checks but fails a creation rule after the current warehouse was
    // archived in the same transaction: the archiving must be rolled back.
    replace("MWH.T60", "NOWHERE-001", 30, 20).statusCode(400);

    given()
        .when()
        .get(PATH + "/" + id)
        .then()
        .statusCode(200)
        .body("businessUnitCode", equalTo("MWH.T60"));
  }

  private static ValidatableResponse create(String code, String location, int capacity, int stock) {
    return given()
        .contentType(ContentType.JSON)
        .body(json(code, location, capacity, stock))
        .when()
        .post(PATH)
        .then();
  }

  private static ValidatableResponse replace(
      String code, String location, int capacity, int stock) {
    return given()
        .contentType(ContentType.JSON)
        .body(json(code, location, capacity, stock))
        .when()
        .post(PATH + "/" + code + "/replacement")
        .then();
  }

  private static String json(String code, String location, int capacity, int stock) {
    return String.format(
        "{\"businessUnitCode\":\"%s\",\"location\":\"%s\",\"capacity\":%d,\"stock\":%d}",
        code, location, capacity, stock);
  }
}
