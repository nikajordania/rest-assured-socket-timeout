package ge.nzhordania;

import io.restassured.RestAssured;
import io.restassured.config.HttpClientConfig;
import io.restassured.config.RestAssuredConfig;
import io.restassured.filter.log.LogDetail;
import io.restassured.filter.log.RequestLoggingFilter;
import io.restassured.filter.log.ResponseLoggingFilter;
import org.apache.http.params.CoreConnectionPNames;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.testng.annotations.BeforeClass;
import org.testng.annotations.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.SocketTimeoutException;

import static io.restassured.RestAssured.given;

public class SocketTimeoutTest {
    private static final Logger timeoutLogger = LogManager.getLogger("TimeoutLogger");

    // Buffers for capturing logs
    private ByteArrayOutputStream requestBaos;
    private ByteArrayOutputStream responseBaos;
    private PrintStream requestPs;
    private PrintStream responsePs;

    @BeforeClass
    public void setup() {
        RestAssured.baseURI = "http://localhost:8080";

        // allocate buffers
        requestBaos = new ByteArrayOutputStream();
        responseBaos = new ByteArrayOutputStream();
        requestPs = new PrintStream(requestBaos, true);
        responsePs = new PrintStream(responseBaos, true);

        // use filters that log into PrintStream
        RestAssured.filters(
                new RequestLoggingFilter(LogDetail.ALL, requestPs),
                new ResponseLoggingFilter(responsePs)
        );

        RestAssured.config = RestAssuredConfig.config()
                .httpClient(HttpClientConfig.httpClientConfig()
                        .setParam(CoreConnectionPNames.SO_TIMEOUT, 2000)
                        .setParam(CoreConnectionPNames.CONNECTION_TIMEOUT, 2000));
    }

    @Test
    public void testTimeoutWithLogging() {
        try {
            given()
                    .when()
                    .get("/sometimes-slow")
                    .then()
                    .statusCode(200);

        } catch (Exception e) {
            Throwable root = getRootCause(e);

            if (root instanceof SocketTimeoutException) {
                timeoutLogger.error("=== Timeout occurred ===\nRequest:\n{}\nResponse (if any):\n{}\nStacktrace:\n{}",
                        requestBaos.toString(),
                        responseBaos.toString(),
                        getStackTrace(root));
            }
            throw e;
        } finally {
            // reset buffers between tests (important if you run many requests)
            requestBaos.reset();
            responseBaos.reset();
        }
    }

    private Throwable getRootCause(Throwable t) {
        Throwable result = t;
        while (result.getCause() != null && result.getCause() != result) {
            result = result.getCause();
        }
        return result;
    }

    private String getStackTrace(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }
}