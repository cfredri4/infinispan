package org.infinispan.telemetry.impl;

import static org.infinispan.commons.util.Util.loadClassStrict;
import static org.infinispan.util.logging.Log.CONTAINER;

import org.infinispan.configuration.global.GlobalConfiguration;
import org.infinispan.factories.AbstractComponentFactory;
import org.infinispan.factories.AutoInstantiableFactory;
import org.infinispan.factories.annotations.DefaultFactoryFor;
import org.infinispan.factories.scopes.Scope;
import org.infinispan.factories.scopes.Scopes;
import org.infinispan.telemetry.InfinispanTelemetry;
import org.infinispan.telemetry.config.OpenTelemetryTracingConfiguration;

@Scope(Scopes.GLOBAL)
@DefaultFactoryFor(classes = InfinispanTelemetry.class)
public class InfinispanTelemetryFactory extends AbstractComponentFactory implements AutoInstantiableFactory {

   @Override
   public Object construct(String componentName) {
      if (!componentName.equals(InfinispanTelemetry.class.getName())) {
         throw CONTAINER.factoryCannotConstructComponent(componentName);
      }

      if (globalConfiguration.tracing().enabled()) {
         try {
            loadClassStrict("io.opentelemetry.api.OpenTelemetry", globalConfiguration.classLoader());
            return OpenTelemetryFactory.create(globalConfiguration);
         } catch (ClassNotFoundException | NoClassDefFoundError e) {
            log.debug("OpenTelemetry tracing is not available because classpath dependencies are missing.", e);
         }
      }

      return new DisabledInfinispanTelemetry();
   }

   // Keep references to optional OpenTelemetry classes out of the component factory.
   private static class OpenTelemetryFactory {
      static InfinispanTelemetry create(GlobalConfiguration configuration) {
         OpenTelemetryTracingConfiguration tracing = configuration.module(OpenTelemetryTracingConfiguration.class);
         if (tracing != null && tracing.openTelemetry() != null) {
            return new OpenTelemetryService(tracing.openTelemetry());
         }
         return new DisabledInfinispanTelemetry();
      }
   }
}
