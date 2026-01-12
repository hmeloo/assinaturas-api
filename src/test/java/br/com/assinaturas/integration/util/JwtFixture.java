package br.com.assinaturas.integration.util;

import io.restassured.response.Response;

import static io.restassured.RestAssured.given;

public class JwtFixture {

    public static String token() {
        Response response = given()
            .when()
            .post("/auth/token")
            .then()
            .statusCode(200)
            .extract()
            .response();

        return response.path("accessToken");
    }
}

