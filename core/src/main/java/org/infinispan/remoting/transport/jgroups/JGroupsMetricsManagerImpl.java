package org.infinispan.remoting.transport.jgroups;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import org.infinispan.commons.stat.MetricInfo;
import org.infinispan.factories.annotations.Inject;
import org.infinispan.factories.annotations.Start;
import org.infinispan.factories.annotations.Stop;
import org.infinispan.factories.scopes.Scope;
import org.infinispan.factories.scopes.Scopes;
import org.infinispan.metrics.impl.MetricsRegistry;
import org.infinispan.metrics.impl.TransportMetricsRegistration;
import org.jgroups.JChannel;
import org.jgroups.stack.Protocol;

import com.google.errorprone.annotations.concurrent.GuardedBy;

/**
 * Concrete implementation of {@link JGroupsMetricsManager}.
 */
@Scope(Scopes.GLOBAL)
public class JGroupsMetricsManagerImpl implements JGroupsMetricsManager {

   @Inject MetricsRegistry registry;

   private final List<ClusterMetrics> otherChannels;
   @Deprecated(forRemoval = true, since = "16.0")
   private final String legacyGlobalPrefix;
   private TransportMetricsRegistration mainChannelRegistry;
   private JChannel mainChannel;
   private volatile boolean stopped = true;

   public JGroupsMetricsManagerImpl(String legacyGlobalPrefix) {
      otherChannels = new CopyOnWriteArrayList<>();
      this.legacyGlobalPrefix = legacyGlobalPrefix;
   }

   @Start
   public void start() {
      stopped = false;
   }

   @Stop
   public synchronized void stop() {
      stopped = true;
      otherChannels.forEach(metrics -> metrics.unregister(registry));
      otherChannels.clear();
      mainChannelRegistry = null;
      mainChannel = null;
   }

   @Override
   public synchronized void onChannelConnected(JChannel channel, boolean isMainChannel) {
      if (stopped) {
         return;
      }
      String nodeName = Objects.requireNonNull(JGroupsTransport.metricsNodeName(channel));
      String clusterName = Objects.requireNonNull(channel.clusterName());
      if (isMainChannel) {
         assert mainChannelRegistry == null;
         mainChannelRegistry = new TransportMetricsRegistration(registry, legacyGlobalPrefix, nodeName, clusterName);
         mainChannel = channel;
      }
      if (otherChannels.stream().map(m -> m.channel).noneMatch(ch -> ch.equals(channel))) {
         otherChannels.add(new ClusterMetrics(channel));
      }
      if (mainChannelRegistry != null) {
         otherChannels.forEach(clusterMetrics -> clusterMetrics.register(mainChannelRegistry));
      }
   }

   @Override
   public synchronized void onChannelDisconnected(JChannel channel) {
      if (stopped) {
         return;
      }
      if (channel == mainChannel) {
         mainChannelRegistry = null;
         mainChannel = null;
      }
      Optional<ClusterMetrics> optMetrics = otherChannels.stream().filter(m -> m.channel.equals(channel)).findFirst();
      if (optMetrics.isEmpty()) {
         return;
      }
      ClusterMetrics metrics = optMetrics.get();
      metrics.unregister(registry);
      otherChannels.remove(metrics);
   }

   private static class ClusterMetrics {
      final JChannel channel;
      final Set<Object> metricsIds;
      @GuardedBy("this")
      private boolean registered;

      ClusterMetrics(JChannel channel) {
         this.channel = channel;
         metricsIds = new HashSet<>(32);
      }

      synchronized void register(TransportMetricsRegistration mainChannel) {
         if (registered) {
            return;
         }
         for (Protocol protocol : channel.getProtocolStack().getProtocols()) {
            Collection<MetricInfo> attributes = JGroupsMetricsMetadata.PROTOCOL_METADATA.get(protocol.getClass());
            if (attributes != null && !attributes.isEmpty()) {
               metricsIds.addAll(mainChannel.registerComponent(protocol, protocol.getName(), channel.clusterName(), attributes));
            }
         }
         registered = true;
      }

      synchronized void unregister(MetricsRegistry registry) {
         registry.unregisterMetrics(metricsIds);
         metricsIds.clear();
         registered = false;
      }
   }
}
