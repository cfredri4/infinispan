package org.infinispan.telemetry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.infinispan.test.TestingUtil.extractComponent;

import org.infinispan.Cache;
import org.infinispan.configuration.cache.ConfigurationBuilder;
import org.infinispan.configuration.global.GlobalConfigurationBuilder;
import org.infinispan.factories.GlobalComponentRegistry;
import org.infinispan.manager.EmbeddedCacheManager;
import org.infinispan.persistence.dummy.DummyInMemoryStoreConfigurationBuilder;
import org.infinispan.persistence.manager.PersistenceManager;
import org.infinispan.persistence.manager.TracedPersistenceManager;
import org.infinispan.telemetry.config.OpenTelemetryTracingConfiguration;
import org.infinispan.telemetry.config.OpenTelemetryTracingConfigurationBuilder;
import org.infinispan.telemetry.impl.DisabledInfinispanTelemetry;
import org.infinispan.test.AbstractInfinispanTest;
import org.infinispan.test.fwk.TestCacheManagerFactory;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.context.Scope;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;

@Tag("functional")
public class EmbeddedOpenTelemetryTest extends AbstractInfinispanTest {

   @Test
   public void testTracing() throws Exception {
      InMemorySpanExporter exporter = InMemorySpanExporter.create();
      try (SdkTracerProvider provider = SdkTracerProvider.builder()
            .addSpanProcessor(SimpleSpanProcessor.create(exporter)).build()) {
         OpenTelemetry openTelemetry = OpenTelemetrySdk.builder().setTracerProvider(provider).build();
         GlobalConfigurationBuilder global = new GlobalConfigurationBuilder().nonClusteredDefault();
         global.addModule(OpenTelemetryTracingConfigurationBuilder.class).openTelemetry(openTelemetry);

         GlobalConfigurationBuilder clone = new GlobalConfigurationBuilder().read(global.build());
         assertThat(clone.build().module(OpenTelemetryTracingConfiguration.class).openTelemetry()).isSameAs(openTelemetry);

         try (EmbeddedCacheManager manager = TestCacheManagerFactory.createCacheManager(clone, cacheConfiguration())) {
            assertThat(manager.getCacheManagerInfo().isTracingEnabled()).isTrue();

            InfinispanTelemetry telemetry = GlobalComponentRegistry.componentOf(manager, InfinispanTelemetry.class);
            assertThat(telemetry.isEnabled()).isTrue();

            Cache<String, String> cache = manager.getCache();
            assertThat(extractComponent(cache, PersistenceManager.class)).isInstanceOf(TracedPersistenceManager.class);

            exporter.reset();
            cache.put("key", "value");
            eventually(() -> exporter.getFinishedSpanItems().stream()
                  .anyMatch(span -> span.getName().equals("writeToAllNonTxStores")));

            Span parent = openTelemetry.getTracer("test").spanBuilder("parent").startSpan();
            try (Scope ignored = parent.makeCurrent()) {
               InfinispanSpanAttributes attributes = new InfinispanSpanAttributes.Builder(SpanCategory.CONTAINER)
                     .withCache(cache.getName(), cache.getCacheConfiguration())
                     .build();
               telemetry.startTraceRequest("embedded", attributes).complete();
            } finally {
               parent.end();
            }

            assertThat(exporter.getFinishedSpanItems())
                  .filteredOn(span -> span.getName().equals("embedded"))
                  .singleElement()
                  .satisfies(span -> assertThat(span.getParentSpanId()).isEqualTo(parent.getSpanContext().getSpanId()));
         }
      }
   }

   @Test
   public void testTracingWithoutProvider() throws Exception {
      GlobalConfigurationBuilder global = new GlobalConfigurationBuilder().nonClusteredDefault();
      assertThat(global.tracing().enabled()).isTrue();
      assertThat(global.build().tracing().enabled()).isTrue();
      assertTracingDisabled(global);
   }

   @Test
   public void testTracingDisabled() throws Exception {
      GlobalConfigurationBuilder global = new GlobalConfigurationBuilder().nonClusteredDefault();
      global.addModule(OpenTelemetryTracingConfigurationBuilder.class).openTelemetry(OpenTelemetry.noop());
      global.tracing().disable();
      assertTracingDisabled(global);
   }

   private void assertTracingDisabled(GlobalConfigurationBuilder global) throws Exception {
      try (EmbeddedCacheManager manager = TestCacheManagerFactory.createCacheManager(global, cacheConfiguration())) {
         assertThat(manager.getCacheManagerInfo().isTracingEnabled()).isFalse();
         InfinispanTelemetry telemetry = GlobalComponentRegistry.componentOf(manager, InfinispanTelemetry.class);
         assertThat(telemetry).isInstanceOf(DisabledInfinispanTelemetry.class);
         assertThat(telemetry.isEnabled()).isFalse();
         assertThat(extractComponent(manager.getCache(), PersistenceManager.class))
               .isNotInstanceOf(TracedPersistenceManager.class);
      }
   }

   private ConfigurationBuilder cacheConfiguration() {
      ConfigurationBuilder builder = new ConfigurationBuilder();
      builder.tracing().enableCategory(SpanCategory.PERSISTENCE);
      builder.persistence().addStore(DummyInMemoryStoreConfigurationBuilder.class);
      return builder;
   }
}
