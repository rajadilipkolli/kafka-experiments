package com.example.quarkuskafkademo;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;

import io.quarkus.test.common.QuarkusTestResource;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;
import io.restassured.http.ContentType;
import java.net.URI;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

@QuarkusTest
@QuarkusTestResource(KafkaTestResource.class)
@QuarkusTestResource(OtelTestResource.class)
public class ProducerConsumerIT {

    @TestHTTPResource("/produce")
    URI produceUri;

    @ConfigProperty(name = "test.tempo.url")
    String tempoUrl;

    @ConfigProperty(name = "test.prometheus.url")
    String prometheusUrl;

    @ConfigProperty(name = "test.loki.url")
    String lokiUrl;

    @Test
    public void testProduceAndConsumePojo() throws InterruptedException {
        String json = "{\"message\":\"hello-test-containers\",\"id\":123}";

        RestAssured.given()
                .baseUri(produceUri.toString() + "/pojo")
                .contentType(ContentType.JSON)
                .body(json)
                .when()
                .post()
                .then()
                .statusCode(202);

        // wait up to 10 seconds for the consumer to receive the message
        String received = KafkaConsumerBean.pollMessage(10, TimeUnit.SECONDS);
        assertThat("Expected a message to be consumed", received, notNullValue());

        // Compare JSON semantically
        JsonMapper mapper = new JsonMapper();
        assertThat(mapper.readTree(received), equalTo(mapper.readTree(json)));

        // Verify OpenTelemetry traces, metrics, and logs were exported to Grafana LGTM
        List<?> traces = awaitNonEmpty(() -> queryTelemetry(tempoUrl, "/api/search", null, null, "traces"));
        assertThat("Expected OpenTelemetry traces to be exported to Tempo", traces, not(empty()));

        List<?> metrics = awaitNonEmpty(
                () -> queryTelemetry(prometheusUrl, "/api/v1/query", "query", "jvm_memory_used_bytes", "data.result"));
        assertThat("Expected OpenTelemetry metrics to be exported to Prometheus", metrics, not(empty()));

        List<?> logs = awaitNonEmpty(() -> queryTelemetry(
                lokiUrl, "/loki/api/v1/query_range", "query", "{service_name=\"quarkus-kafka-demo\"}", "data.result"));
        assertThat("Expected OpenTelemetry logs to be exported to Loki", logs, not(empty()));

        RestAssured.given().when().get("/q/health/live").then().statusCode(200).body("status", equalTo("UP"));
        RestAssured.given().when().get("/q/health/ready").then().statusCode(200).body("status", equalTo("UP"));
    }

    private static List<?> queryTelemetry(
            String baseUri, String path, String queryParamName, String queryParamValue, String jsonPath) {
        var request = RestAssured.given().baseUri(baseUri);
        if (queryParamName != null) {
            request.queryParam(queryParamName, queryParamValue);
        }
        var response = request.when().get(path);
        return response.statusCode() == 200 ? response.jsonPath().getList(jsonPath) : List.of();
    }

    private static List<?> awaitNonEmpty(Supplier<List<?>> query) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < deadline) {
            List<?> result = query.get();
            if (result != null && !result.isEmpty()) {
                return result;
            }
            Thread.sleep(250);
        }
        return List.of();
    }
}
