package com.example.quarkuskafkademo;

import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import java.time.Duration;
import java.util.Map;
import org.testcontainers.grafana.LgtmStackContainer;
import org.testcontainers.utility.DockerImageName;

public class OtelTestResource implements QuarkusTestResourceLifecycleManager {

    private LgtmStackContainer lgtm;

    @Override
    public Map<String, String> start() {
        lgtm = new LgtmStackContainer(DockerImageName.parse("grafana/otel-lgtm:0.43.0"))
                .withStartupTimeout(Duration.ofMinutes(2));
        lgtm.start();

        return Map.of(
                "quarkus.otel.exporter.otlp.protocol",
                "http/protobuf",
                "quarkus.otel.exporter.otlp.endpoint",
                lgtm.getOtlpHttpUrl(),
                "quarkus.otel.bsp.schedule.delay",
                "200ms",
                "quarkus.otel.blrp.schedule.delay",
                "200ms",
                "quarkus.otel.metric.export.interval",
                "500ms",
                "test.tempo.url",
                lgtm.getTempoUrl(),
                "test.prometheus.url",
                lgtm.getPrometheusHttpUrl(),
                "test.loki.url",
                lgtm.getLokiUrl());
    }

    @Override
    public void stop() {
        if (lgtm != null) {
            lgtm.stop();
        }
    }
}
