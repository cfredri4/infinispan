package org.infinispan.remoting.transport.jgroups;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import org.infinispan.configuration.cache.CacheMode;
import org.infinispan.configuration.global.GlobalConfigurationBuilder;
import org.infinispan.metrics.config.MicrometerMeterRegisterConfigurationBuilder;
import org.infinispan.test.MultipleCacheManagersTest;
import org.infinispan.test.fwk.JGroupsConfigBuilder;
import org.infinispan.test.fwk.TransportFlags;
import org.infinispan.testing.TestResourceTracker;
import org.jgroups.JChannel;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import io.micrometer.core.instrument.Timer;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

@Tag("functional")
public class JGroupsProtocolMetricsTest extends MultipleCacheManagersTest {

   private final SimpleMeterRegistry defaultRegistry = new SimpleMeterRegistry();
   private final SimpleMeterRegistry disabledRegistry = new SimpleMeterRegistry();

   @Override
   protected void createCacheManagers() throws Exception {
      var defaultBuilder = defaultGlobalConfigurationBuilder();
      configureMetrics(defaultBuilder, defaultRegistry);
      addClusterEnabledCacheManager(defaultBuilder, getDefaultClusteredCacheConfig(CacheMode.REPL_SYNC, false));

      var flags = new TransportFlags();
      String config = JGroupsConfigBuilder.getJGroupsConfig(TestResourceTracker.getCurrentTestName(), flags);
      var channel = new JChannel(new ByteArrayInputStream(config.getBytes(StandardCharsets.UTF_8)));
      var disabledBuilder = defaultGlobalConfigurationBuilder();
      disabledBuilder.transport().transport(new JGroupsTransport(channel).setRegisterJGroupsMetrics(false));
      configureMetrics(disabledBuilder, disabledRegistry);
      addClusterEnabledCacheManager(disabledBuilder, getDefaultClusteredCacheConfig(CacheMode.REPL_SYNC, false), flags);

      waitForClusterToForm();
   }

   @Override
   @AfterAll
   protected void destroy() {
      try {
         super.destroy();
      } finally {
         defaultRegistry.close();
         disabledRegistry.close();
      }
   }

   @Test
   public void testDisableJGroupsProtocolMetrics() {
      assertTrue(hasProtocolMetrics(defaultRegistry));
      long previousCount = syncRequestCount(disabledRegistry);
      cache(1).put("key", "value");
      assertEquals("value", cache(0).get("key"));
      assertFalse(hasProtocolMetrics(disabledRegistry));
      assertTrue(syncRequestCount(disabledRegistry) > previousCount);
   }

   private static void configureMetrics(GlobalConfigurationBuilder builder, SimpleMeterRegistry registry) {
      builder.metrics().gauges(true).histograms(true).legacy(false);
      builder.addModule(MicrometerMeterRegisterConfigurationBuilder.class).meterRegistry(registry);
   }

   private static boolean hasProtocolMetrics(SimpleMeterRegistry registry) {
      return registry.getMeters().stream()
            .map(meter -> meter.getId().getName())
            .anyMatch(name -> name.startsWith("jgroups_") && !name.startsWith("jgroups_stats_"));
   }

   private static long syncRequestCount(SimpleMeterRegistry registry) {
      return registry.find("jgroups_stats_sync_requests").timers().stream().mapToLong(Timer::count).sum();
   }
}
