package com.fulfilment.application.monolith.products;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.core.IsNot.not;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

@QuarkusTest
public class ProductEndpointTest {

  @Test
  public void testCrudProduct() {
    final String path = "product";

    // List all, should have all 3 products the database has initially:
    given()
        .when()
        .get(path)
        .then()
        .statusCode(200)
        .body(containsString("TONSTAD"), containsString("KALLAX"), containsString("BESTÅ"));

    // Delete the TONSTAD:
    given().when().delete(path + "/1").then().statusCode(204);

    // List all, TONSTAD should be missing now:
    given()
        .when()
        .get(path)
        .then()
        .statusCode(200)
        .body(not(containsString("TONSTAD")), containsString("KALLAX"), containsString("BESTÅ"));
  }

  @Test
  public void testCreateUpdateAndGetProduct() {
    final String path = "product";

    int id =
        given()
            .contentType(ContentType.JSON)
            .body("{\"name\":\"HEMNES\",\"stock\":4}")
            .when()
            .post(path)
            .then()
            .statusCode(201)
            .extract()
            .path("id");

    given()
        .contentType(ContentType.JSON)
        .body("{\"name\":\"HEMNES-2\",\"description\":\"bookcase\",\"price\":49.99,\"stock\":6}")
        .when()
        .put(path + "/" + id)
        .then()
        .statusCode(200);

    given()
        .when()
        .get(path + "/" + id)
        .then()
        .statusCode(200)
        .body("name", equalTo("HEMNES-2"))
        .body("stock", equalTo(6));
  }

  @Test
  public void testInvalidProductRequestsAreRejected() {
    final String path = "product";

    // id must not be sent on create
    given()
        .contentType(ContentType.JSON)
        .body("{\"id\":99,\"name\":\"WITH-ID\"}")
        .when()
        .post(path)
        .then()
        .statusCode(422);
    // name is required on update
    given()
        .contentType(ContentType.JSON)
        .body("{\"stock\":1}")
        .when()
        .put(path + "/2")
        .then()
        .statusCode(422);
    // unknown ids
    given().when().get(path + "/9999").then().statusCode(404);
    given().when().delete(path + "/9999").then().statusCode(404);
    given()
        .contentType(ContentType.JSON)
        .body("{\"name\":\"NOBODY\"}")
        .when()
        .put(path + "/9999")
        .then()
        .statusCode(404)
        .body("code", equalTo(404));
  }
}
