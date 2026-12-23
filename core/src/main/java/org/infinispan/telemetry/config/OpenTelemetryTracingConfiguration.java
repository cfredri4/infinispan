package org.infinispan.telemetry.config;

import java.util.Objects;

import org.infinispan.commons.configuration.BuiltBy;
import org.infinispan.configuration.serializing.SerializedWith;

import io.opentelemetry.api.OpenTelemetry;

/**
 * Configuration for an application-supplied {@link OpenTelemetry} instance.
 *
 * @since 16.4
 */
@BuiltBy(OpenTelemetryTracingConfigurationBuilder.class)
@SerializedWith(OpenTelemetryTracingConfigurationSerializer.class)
public class OpenTelemetryTracingConfiguration {

   private final OpenTelemetry openTelemetry;

   public OpenTelemetryTracingConfiguration(OpenTelemetry openTelemetry) {
      this.openTelemetry = openTelemetry;
   }

   /**
    * @return The supplied {@link OpenTelemetry} instance or {@code null} if not configured.
    */
   public OpenTelemetry openTelemetry() {
      return openTelemetry;
   }

   @Override
   public boolean equals(Object o) {
      if (this == o) return true;
      if (!(o instanceof OpenTelemetryTracingConfiguration that)) return false;
      return Objects.equals(openTelemetry, that.openTelemetry);
   }

   @Override
   public int hashCode() {
      return Objects.hashCode(openTelemetry);
   }
}
