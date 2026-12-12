package com.fulfilment.application.monolith.fulfilment;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.Matchers.hasSize;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import io.restassured.response.ValidatableResponse;
import org.junit.jupiter.api.Test;

/**
 * Every test creates its own store and products, and uses its own warehouse where the "5 products
 * per warehouse" rule could otherwise leak between tests. The seed warehouses MWH.001, MWH.012
 * and MWH.023 are only used where that rule is not in play.
 */
@QuarkusTest
public class FulfilmentResourceTest {

  private static final String PATH = "fulfilment";

  @Test
  public void assignsListsAndRemoves() {
    long store = createStore("FF-STORE-CRUD");
    long product = createProduct("FF-PRODUCT-CRUD");

    int id =
        assign(store, product, "MWH.001")
            .statusCode(201)
            .body("storeId", equalTo((int) store))
            .body("warehouseBusinessUnitCode", equalTo("MWH.001"))
            .extract()
            .path("id");

    given().when().get(PATH + "?storeId=" + store).then().statusCode(200).body("$", hasSize(1));
    given().when().get(PATH).then().statusCode(200).body(containsString("MWH.001"));

    given().when().delete(PATH + "/" + id).then().statusCode(204);
    given().when().delete(PATH + "/" + id).then().statusCode(404);
    given().when().get(PATH + "?storeId=" + store).then().statusCode(200).body("$", hasSize(0));
  }

  @Test
  public void rejectsIncompleteOrUnknownReferences() {
    long store = createStore("FF-STORE-REFS");
    long product = createProduct("FF-PRODUCT-REFS");

    given().contentType(ContentType.JSON).body("{}").when().post(PATH).then().statusCode(400);
    given()
        .contentType(ContentType.JSON)
        .body("{\"id\":1,\"storeId\":1,\"productId\":1,\"warehouseBusinessUnitCode\":\"MWH.001\"}")
        .when()
        .post(PATH)
        .then()
        .statusCode(400);
    assign(9999, product, "MWH.001").statusCode(404);
    assign(store, 9999, "MWH.001").statusCode(404);
    assign(store, product, "MWH.404").statusCode(404);
  }

  @Test
  public void rejectsDuplicateAssignment() {
    long store = createStore("FF-STORE-DUP");
    long product = createProduct("FF-PRODUCT-DUP");

    assign(store, product, "MWH.001").statusCode(201);
    assign(store, product, "MWH.001").statusCode(409);
  }

  @Test
  public void productIsFulfilledByAtMostTwoWarehousesPerStore() {
    long store = createStore("FF-STORE-RULE1");
    long otherStore = createStore("FF-STORE-RULE1-B");
    long product = createProduct("FF-PRODUCT-RULE1");

    assign(store, product, "MWH.001").statusCode(201);
    assign(store, product, "MWH.012").statusCode(201);
    assign(store, product, "MWH.023")
        .statusCode(400)
        .body("error", containsString("already fulfilled by 2 warehouses"));

    // the limit is per store: the same product can still be assigned for another store
    assign(otherStore, product, "MWH.023").statusCode(201);
  }

  @Test
  public void storeIsFulfilledByAtMostThreeWarehouses() {
    long store = createStore("FF-STORE-RULE2");
    long productA = createProduct("FF-PRODUCT-RULE2-A");
    long productB = createProduct("FF-PRODUCT-RULE2-B");
    createWarehouse("MWH.F01");

    assign(store, productA, "MWH.001").statusCode(201);
    assign(store, productA, "MWH.012").statusCode(201);
    assign(store, productB, "MWH.023").statusCode(201);
    assign(store, productB, "MWH.F01")
        .statusCode(400)
        .body("error", containsString("already fulfilled by 3 warehouses"));

    // a warehouse that already serves the store can take on another product
    assign(store, productB, "MWH.001").statusCode(201);
  }

  @Test
  public void warehouseStoresAtMostFiveTypesOfProducts() {
    long store = createStore("FF-STORE-RULE3");
    long otherStore = createStore("FF-STORE-RULE3-B");
    long firstProduct = 0;
    createWarehouse("MWH.F02");

    for (int i = 1; i <= 5; i++) {
      long product = createProduct("FF-PRODUCT-RULE3-" + i);
      if (i == 1) {
        firstProduct = product;
      }
      assign(store, product, "MWH.F02").statusCode(201);
    }

    assign(store, createProduct("FF-PRODUCT-RULE3-6"), "MWH.F02")
        .statusCode(400)
        .body("error", containsString("already stores 5 types"));

    // a product the warehouse already stores does not count as a new type
    assign(otherStore, firstProduct, "MWH.F02").statusCode(201);
  }

  private static ValidatableResponse assign(long storeId, long productId, String warehouseCode) {
    return given()
        .contentType(ContentType.JSON)
        .body(
            String.format(
                "{\"storeId\":%d,\"productId\":%d,\"warehouseBusinessUnitCode\":\"%s\"}",
                storeId, productId, warehouseCode))
        .when()
        .post(PATH)
        .then();
  }

  private static long createStore(String name) {
    return createAndGetId("store", name);
  }

  private static long createProduct(String name) {
    return createAndGetId("product", name);
  }

  private static long createAndGetId(String path, String name) {
    int id =
        given()
            .contentType(ContentType.JSON)
            .body("{\"name\":\"" + name + "\"}")
            .when()
            .post(path)
            .then()
            .statusCode(201)
            .extract()
            .path("id");
    return id;
  }

  /** AMSTERDAM-001 allows 5 warehouses / capacity 100 and holds one seed warehouse of 50. */
  private static void createWarehouse(String code) {
    given()
        .contentType(ContentType.JSON)
        .body(
            "{\"businessUnitCode\":\""
                + code
                + "\",\"location\":\"AMSTERDAM-001\",\"capacity\":10,\"stock\":0}")
        .when()
        .post("warehouse")
        .then()
        .statusCode(201);
  }
}
