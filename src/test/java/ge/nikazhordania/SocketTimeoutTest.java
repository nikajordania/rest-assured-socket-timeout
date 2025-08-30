package ge.nikazhordania;

import io.restassured.RestAssured;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import org.apache.http.params.CoreConnectionPNames;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import static io.restassured.RestAssured.given;

public class SocketTimeoutTest {
    @BeforeClass
    public void setup() {
        RestAssured.baseURI = "http://localhost:8080";
        RestAssured.filters(new TimeoutLoggingFilter());

        RestAssured.config = RestAssuredConfig.config()
                .httpClient(HttpClientConfig.httpClientConfig()
                        .setParam(CoreConnectionPNames.SO_TIMEOUT, 2000)
                        .setParam(CoreConnectionPNames.CONNECTION_TIMEOUT, 2000));
    }

    @Test
    public void testTimeoutWithLogging() {
        given()
                .when()
                .get("/sometimes-slow")
                .then()
                .statusCode(200);
    }
}