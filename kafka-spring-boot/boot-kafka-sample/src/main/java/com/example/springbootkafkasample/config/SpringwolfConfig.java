package com.example.springbootkafkasample.config;

import io.github.springwolf.core.configuration.properties.SpringwolfConfigConstants;
import io.github.springwolf.core.controller.publish.dtos.MessageDto;
import io.github.springwolf.plugins.kafka.configuration.properties.SpringwolfKafkaConfigConstants;
import io.github.springwolf.plugins.kafka.producer.SpringwolfKafkaTemplateProvider;
import io.github.springwolf.plugins.kafka.publish.SpringwolfKafkaPublisher;
import java.util.Map;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = SpringwolfConfigConstants.SPRINGWOLF_ENABLED, havingValue = "true", matchIfMissing = true)
class SpringwolfConfig {

    @Bean
    @ConditionalOnProperty(
            prefix = SpringwolfKafkaConfigConstants.SPRINGWOLF_KAFKA_CONFIG_PREFIX,
            name = SpringwolfKafkaConfigConstants.SPRINGWOLF_KAFKA_PLUGIN_PUBLISHING_ENABLED,
            havingValue = "true")
    SpringwolfKafkaPublisher springwolfKafkaProducer(SpringwolfKafkaTemplateProvider springwolfKafkaTemplateProvider) {
        return new SpringwolfKafkaPublisher(springwolfKafkaTemplateProvider) {
            @Override
            public void send(String topic, String key, Map<String, MessageDto.HeaderValue> headers, Object payload) {
                // Listeners expect UUID keys (UUIDDeserializer); generate one when omitted in the UI
                String uuidKey = (key == null || key.isBlank())
                        ? UUID.randomUUID().toString()
                        : UUID.fromString(key.trim()).toString();
                super.send(topic, uuidKey, headers, payload);
            }
        };
    }
}
