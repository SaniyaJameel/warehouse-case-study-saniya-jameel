package com.fulfilment.application.monolith.stores;

import static io.restassured.RestAssured.given;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.hasItems;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.http.ContentType;
import org.junit.jupiter.api.Test;

/**
 * The legacy gateway is mocked so the tests can check when it is called. The key cases are the
 * two "rolled back" tests: the legacy system must not be notified of changes that never reached
 * our database.
 */
@QuarkusTest
public class StoreResourceTest {

  private static final String PATH = "store";

  @InjectMock LegacyStoreManagerGateway legacyGateway;

  @Test
  public void listsAndGetsStores() {
    given().when().get(PATH).then().statusCode(200).body("name", hasItems("KALLAX", "BESTÅ"));
    given().when().get(PATH + "/2").then().statusCode(200).body("name", equalTo("KALLAX"));
    given().when().get(PATH + "/9999").then().statusCode(404);
  }

  @Test
  public void createNotifiesLegacySystemAfterCommit() {
    int id = createStore("STORE-CREATE", 7);

    // the store is committed: it can be read back through a new request
    given().when().get(PATH + "/" + id).then().statusCode(200);
    verify(legacyGateway)
        .createStoreOnLegacySystem(
            argThat(s -> s.id == id && s.name.equals("STORE-CREATE")));
  }

  @Test
  public void createThatIsRolledBackDoesNotNotifyLegacySystem() {
    // "TONSTAD" is a seed store and the name is unique: the insert fails when the transaction
    // commits, which is after the resource method (and its event) has completed.
    given()
        .contentType(ContentType.JSON)
        .body(json("TONSTAD", 1))
        .when()
        .post(PATH)
        .then()
        .statusCode(409);

    verifyNoInteractions(legacyGateway);
  }

  @Test
  public void createWithIdIsRejected() {
    given()
        .contentType(ContentType.JSON)
        .body("{\"id\":50,\"name\":\"STORE-WITH-ID\"}")
        .when()
        .post(PATH)
        .then()
        .statusCode(422);

    verifyNoInteractions(legacyGateway);
  }

  @Test
  public void updateNotifiesLegacySystemWithCommittedState() {
    int id = createStore("STORE-UPDATE", 1);

    given()
        .contentType(ContentType.JSON)
        .body(json("STORE-UPDATED", 9))
        .when()
        .put(PATH + "/" + id)
        .then()
        .statusCode(200)
        .body("name", equalTo("STORE-UPDATED"))
        .body("quantityProductsInStock", equalTo(9));

    verify(legacyGateway)
        .updateStoreOnLegacySystem(
            argThat(
                s ->
                    s.id == id
                        && s.name.equals("STORE-UPDATED")
                        && s.quantityProductsInStock == 9));
  }

  @Test
  public void updateThatIsRolledBackDoesNotNotifyLegacySystem() {
    int id = createStore("STORE-UPDATE-DUP", 1);

    // renaming to the name of another store violates the unique constraint at commit
    given()
        .contentType(ContentType.JSON)
        .body(json("KALLAX", 1))
        .when()
        .put(PATH + "/" + id)
        .then()
        .statusCode(409);

    verify(legacyGateway, never()).updateStoreOnLegacySystem(any());
  }

  @Test
  public void updateValidatesInput() {
    given()
        .contentType(ContentType.JSON)
        .body("{\"quantityProductsInStock\":3}")
        .when()
        .put(PATH + "/2")
        .then()
        .statusCode(422);
    given()
        .contentType(ContentType.JSON)
        .body(json("NOBODY", 1))
        .when()
        .put(PATH + "/9999")
        .then()
        .statusCode(404);

    verifyNoInteractions(legacyGateway);
  }

  @Test
  public void patchChangesOnlyTheFieldsProvided() {
    int id = createStore("STORE-PATCH", 4);

    given()
        .contentType(ContentType.JSON)
        .body("{\"quantityProductsInStock\":8}")
        .when()
        .patch(PATH + "/" + id)
        .then()
        .statusCode(200)
        .body("name", equalTo("STORE-PATCH"))
        .body("quantityProductsInStock", equalTo(8));

    given()
        .contentType(ContentType.JSON)
        .body("{\"name\":\"STORE-PATCHED\"}")
        .when()
        .patch(PATH + "/" + id)
        .then()
        .statusCode(200)
        .body("name", equalTo("STORE-PATCHED"))
        .body("quantityProductsInStock", equalTo(8));

    verify(legacyGateway)
        .updateStoreOnLegacySystem(argThat(s -> s.name.equals("STORE-PATCHED")));
  }

  @Test
  public void patchOfUnknownStoreReturns404() {
    given()
        .contentType(ContentType.JSON)
        .body(json("NOBODY", 1))
        .when()
        .patch(PATH + "/9999")
        .then()
        .statusCode(404);
  }

  @Test
  public void deletesStore() {
    int id = createStore("STORE-DELETE", 1);

    given().when().delete(PATH + "/" + id).then().statusCode(204);
    given().when().get(PATH + "/" + id).then().statusCode(404);
    given().when().delete(PATH + "/" + id).then().statusCode(404);
  }

  private static int createStore(String name, int quantity) {
    return given()
        .contentType(ContentType.JSON)
        .body(json(name, quantity))
        .when()
        .post(PATH)
        .then()
        .statusCode(201)
        .body("id", notNullValue())
        .extract()
        .path("id");
  }

  private static String json(String name, int quantity) {
    return String.format("{\"name\":\"%s\",\"quantityProductsInStock\":%d}", name, quantity);
  }
}
