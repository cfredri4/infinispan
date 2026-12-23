package org.infinispan.server.core.telemetry;

import static org.assertj.core.api.Assertions.assertThat;

import org.infinispan.configuration.global.GlobalConfigurationBuilder;
import org.infinispan.factories.GlobalComponentRegistry;
import org.infinispan.manager.EmbeddedCacheManager;
import org.infinispan.telemetry.InfinispanTelemetry;
import org.infinispan.test.AbstractInfinispanTest;
import org.infinispan.test.fwk.TestCacheManagerFactory;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("functional")
public class TelemetryServiceFactoryTest extends AbstractInfinispanTest {

   @Test
   public void testTracingWithoutCollector() throws Exception {
      assertTracingDisabled(new GlobalConfigurationBuilder().nonClusteredDefault());
   }

   @Test
   public void testTracingDisabledWithCollector() throws Exception {
      GlobalConfigurationBuilder global = new GlobalConfigurationBuilder().nonClusteredDefault();
      global.tracing().collectorEndpoint(TelemetryServiceFactory.IN_MEMORY_COLLECTOR_ENDPOINT).disable();
      assertTracingDisabled(global);
   }

   private void assertTracingDisabled(GlobalConfigurationBuilder global) throws Exception {
      try (EmbeddedCacheManager manager = TestCacheManagerFactory.createServerModeCacheManager(global)) {
         assertThat(GlobalComponentRegistry.componentOf(manager, InfinispanTelemetry.class).isEnabled()).isFalse();
         assertThat(manager.getCacheManagerInfo().isTracingEnabled()).isFalse();
      }
   }
}
