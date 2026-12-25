package org.sanmarcux.samples.sakila.config;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.instrumentation.logback.appender.v1_0.OpenTelemetryAppender;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The one piece of OpenTelemetry that Spring Boot leaves to the application. Logback starts before
 * Spring does, so the appender in {@code logback-spring.xml} has to be given the exporter
 * afterwards. It keeps the lines written until then and sends them too.
 */
@Configuration
public class ObservabilityConfiguration {

    @Bean
    public InitializingBean openTelemetryLogs(OpenTelemetry openTelemetry) {
        return () -> OpenTelemetryAppender.install(openTelemetry);
    }
}
