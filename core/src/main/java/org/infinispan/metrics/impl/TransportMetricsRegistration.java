package org.infinispan.metrics.impl;

import static org.infinispan.metrics.Constants.JGROUPS_CLUSTER_TAG_NAME;
import static org.infinispan.metrics.Constants.JGROUPS_PREFIX;
import static org.infinispan.metrics.Constants.NODE_TAG_NAME;
import static org.infinispan.metrics.Constants.VENDOR_PREFIX;

import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.infinispan.commons.stat.MetricInfo;

/**
 * Registers transport and protocol metrics with a shared naming and tagging convention.
 */
public final class TransportMetricsRegistration {

   private final MetricsRegistry registry;
   @Deprecated(forRemoval = true, since = "16.0")
   private final String legacyGlobalPrefix;
   private final String nodeName;
   private final String clusterName;

   public TransportMetricsRegistration(MetricsRegistry registry, String legacyGlobalPrefix, String nodeName, String clusterName) {
      this.registry = registry;
      this.legacyGlobalPrefix = legacyGlobalPrefix;
      this.nodeName = Objects.requireNonNull(nodeName);
      this.clusterName = Objects.requireNonNull(clusterName);
   }

   public Set<Object> registerComponent(Object instance, String component, Collection<MetricInfo> attributes) {
      return registerComponent(instance, component, clusterName, attributes);
   }

   public Set<Object> registerComponent(Object instance, String component, String clusterName, Collection<MetricInfo> attributes) {
      Map<String, String> tags = Map.of(NODE_TAG_NAME, nodeName, JGROUPS_CLUSTER_TAG_NAME, clusterName);
      if (registry.legacy()) {
         return registry.registerMetrics(instance, attributes, VENDOR_PREFIX + metricPrefix(clusterName, component.toLowerCase()), tags);
      } else {
         return registry.registerMetrics(instance, attributes, JGROUPS_PREFIX + component.toLowerCase() + "_", tags);
      }
   }

   @Deprecated(forRemoval = true, since = "16.0")
   private String metricPrefix(String clusterName, String componentName) {
      var builder = new StringBuilder();
      if (legacyGlobalPrefix != null && !legacyGlobalPrefix.isEmpty()) {
         builder.append(legacyGlobalPrefix).append("_");
      }
      builder.append(JGROUPS_PREFIX);
      if (!registry.namesAsTags()) {
         builder.append(clusterName).append("_");
      }
      return builder.append(componentName).append("_").toString();
   }
}
