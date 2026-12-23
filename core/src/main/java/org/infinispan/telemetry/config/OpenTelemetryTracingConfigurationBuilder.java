package org.infinispan.telemetry.config;

import java.util.Objects;

import org.infinispan.commons.configuration.Builder;
import org.infinispan.commons.configuration.Combine;
import org.infinispan.commons.configuration.attributes.AttributeSet;
import org.infinispan.configuration.global.AbstractGlobalConfigurationBuilder;
import org.infinispan.configuration.global.GlobalConfigurationBuilder;

import io.opentelemetry.api.OpenTelemetry;

/**
 * Builder to supply an {@link OpenTelemetry} instance for tracing in embedded Infinispan.
 * The application is responsible for configuring and managing the lifecycle of the instance.
 *
 * @since 16.4
 */
public class OpenTelemetryTracingConfigurationBuilder extends AbstractGlobalConfigurationBuilder implements Builder<OpenTelemetryTracingConfiguration> {

   private OpenTelemetry openTelemetry;

   public OpenTelemetryTracingConfigurationBuilder(GlobalConfigurationBuilder builder) {
      super(builder);
   }

   @Override
   public AttributeSet attributes() {
      return AttributeSet.EMPTY;
   }

   /**
    * Sets the {@link OpenTelemetry} instance to use for tracing.
    *
    * @param openTelemetry The instance to use or {@code null} to leave tracing unconfigured.
    * @return this builder.
    */
   public OpenTelemetryTracingConfigurationBuilder openTelemetry(OpenTelemetry openTelemetry) {
      this.openTelemetry = openTelemetry;
      return this;
   }

   @Override
   public OpenTelemetryTracingConfiguration create() {
      return new OpenTelemetryTracingConfiguration(openTelemetry);
   }

   @Override
   public OpenTelemetryTracingConfigurationBuilder read(OpenTelemetryTracingConfiguration template, Combine combine) {
      return openTelemetry(template.openTelemetry());
   }

   @Override
   public boolean equals(Object o) {
      if (this == o) return true;
      if (!(o instanceof OpenTelemetryTracingConfigurationBuilder that)) return false;
      return Objects.equals(openTelemetry, that.openTelemetry);
   }

   @Override
   public int hashCode() {
      return Objects.hashCode(openTelemetry);
   }
}
