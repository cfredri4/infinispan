package org.infinispan.telemetry.config;

import org.infinispan.commons.configuration.io.ConfigurationWriter;
import org.infinispan.configuration.serializing.ConfigurationSerializer;

/**
 * No-op serializer: the application-supplied OpenTelemetry instance cannot be serialized.
 *
 * @since 16.4
 */
public class OpenTelemetryTracingConfigurationSerializer implements ConfigurationSerializer<OpenTelemetryTracingConfiguration> {
   @Override
   public void serialize(ConfigurationWriter writer, OpenTelemetryTracingConfiguration configuration) {
      //no-op
   }
}
