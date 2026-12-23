package org.infinispan.remoting.transport;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.function.IntConsumer;

import org.infinispan.commons.stat.CounterTracker;
import org.infinispan.commons.stat.DistributionSummaryTracker;
import org.infinispan.commons.stat.MetricInfo;
import org.infinispan.commons.stat.TimerTracker;
import org.infinispan.commons.time.TimeService;
import org.infinispan.factories.annotations.Inject;
import org.infinispan.factories.annotations.Start;
import org.infinispan.factories.annotations.Stop;
import org.infinispan.factories.scopes.Scope;
import org.infinispan.factories.scopes.Scopes;
import org.infinispan.metrics.Constants;
import org.infinispan.metrics.impl.MetricUtils;
import org.infinispan.metrics.impl.MetricsRegistry;
import org.infinispan.metrics.impl.TransportMetricsRegistration;
import org.infinispan.notifications.Listener;
import org.infinispan.notifications.cachemanagerlistener.CacheManagerNotifier;
import org.infinispan.notifications.cachemanagerlistener.annotation.Merged;
import org.infinispan.notifications.cachemanagerlistener.annotation.ViewChanged;
import org.infinispan.notifications.cachemanagerlistener.event.ViewChangedEvent;

import com.google.errorprone.annotations.concurrent.GuardedBy;

/**
 * Concrete implementation of {@link TransportMetricsManager}.
 * <p>
 * It listens on view change to remove metrics for members that left the cluster.
 */
@Scope(Scopes.GLOBAL)
@Listener
public class TransportMetricsManagerImpl implements TransportMetricsManager {

   @Inject CacheManagerNotifier notifier;
   @Inject MetricsRegistry registry;
   @Inject TimeService timeService;

   private final Map<Address, DestinationMetrics> perDestinationMetrics;
   private final boolean histogramEnabled;
   @Deprecated(forRemoval = true, since = "16.0")
   private final String legacyGlobalPrefix;
   private volatile TransportMetricsRegistration registration;
   private volatile boolean stopped = true;

   public TransportMetricsManagerImpl(boolean histogramEnabled, String legacyGlobalPrefix) {
      this.histogramEnabled = histogramEnabled;
      perDestinationMetrics = new ConcurrentHashMap<>(16);
      this.legacyGlobalPrefix = legacyGlobalPrefix;
   }

   @Start
   public void start() {
      stopped = false;
      notifier.addListener(this);
   }

   @Stop
   public synchronized void stop() {
      stopped = true;
      notifier.removeListener(this);
      perDestinationMetrics.values().forEach(metrics -> metrics.unregister(registry));
      perDestinationMetrics.clear();
      registration = null;
   }

   @ViewChanged
   @Merged
   public void onViewChanged(ViewChangedEvent event) {
      if (stopped) {
         return;
      }
      var leftMembers = new HashSet<>(perDestinationMetrics.keySet());
      event.getNewMembers().forEach(leftMembers::remove);

      for (Address node : leftMembers) {
         perDestinationMetrics.computeIfPresent(node, (unused, metrics) -> {
            metrics.unregister(registry);
            return null;
         });
      }
   }

   @Override
   public RequestTracker trackRequest(Address destination) {
      if (stopped) {
         return new NoOpRequestTracker(destination);
      }
      var metrics = get(destination);
      if (metrics == null) {
         return new NoOpRequestTracker(destination);
      }
      return new RequestTrackerImpl(destination, metrics, timeService);
   }

   @Override
   public void recordMessageSent(Address destination, int bytesSent, boolean async) {
      if (stopped) {
         return;
      }
      var metrics = get(destination);
      if (metrics == null) {
         return;
      }
      metrics.incrementBytesSent(bytesSent);
      if (async) {
         metrics.incrementAsyncRequests();
      }
   }

   @Override
   public synchronized void onTransportConnected(String nodeName, String clusterName) {
      if (stopped) {
         return;
      }
      assert registration == null;
      registration = new TransportMetricsRegistration(registry, legacyGlobalPrefix, nodeName, clusterName);
   }

   @Override
   public synchronized void onTransportDisconnected() {
      registration = null;
   }

   private DestinationMetrics get(Address dst) {
      assert dst != null;
      return perDestinationMetrics.computeIfAbsent(dst, this::createDestinationMetrics);
   }

   private DestinationMetrics createDestinationMetrics(Address destination) {
      assert destination != null;
      var statsRegistry = registration;
      if (statsRegistry == null) {
         return null;
      }

      var attributes = createAttributes(destination.toString());

      // DestinationMetricsBuilder stores the references for timers/counters/etc.
      DestinationMetricsBuilder builder = new DestinationMetricsBuilder();
      // registerMetrics sets all the fields
      var metricsIds = statsRegistry.registerComponent(builder, "stats", attributes);
      // create DestinationMetrics
      return builder.build(metricsIds, histogramEnabled);
   }

   private Collection<MetricInfo> createAttributes(String dst) {
      var tags = Map.of(Constants.TARGET_NODE, dst);
      List<MetricInfo> attrs = new ArrayList<>(4);
      attrs.add(MetricUtils.createCounter("AsyncRequests", "Number of asynchronous requests to " + dst,
            DestinationMetricsBuilder::setAsyncRequests, tags));
      attrs.add(MetricUtils.createCounter("TimedOutRequests", "Number of timed out requests to " + dst,
            DestinationMetricsBuilder::setTimedOutRequests, tags));

      if (histogramEnabled) {
         attrs.add(MetricUtils.createTimer("SyncRequests", "Number of synchronous requests to " + dst,
               DestinationMetricsBuilder::setSyncRequests, tags));
         attrs.add(MetricUtils.createDistributionSummary("BytesSent", "Bytes sent to " + dst,
               DestinationMetricsBuilder::setBytesSentSummary, tags));
      } else {
         attrs.add(MetricUtils.createFunctionTimer("SyncRequests", "Number of synchronous requests to " + dst,
               DestinationMetricsBuilder::setSyncRequests, tags));
         attrs.add(MetricUtils.createCounter("BytesSent", "Bytes sent to " + dst,
               DestinationMetricsBuilder::setBytesSentCounter, tags));
      }
      return attrs;
   }

   private static class DestinationMetricsBuilder {
      TimerTracker syncRequests;
      CounterTracker asyncRequests;
      CounterTracker timedOutRequests;
      DistributionSummaryTracker bytesSentSummary;
      CounterTracker bytesSentCounter;

      void setSyncRequests(TimerTracker syncRequests) {
         this.syncRequests = syncRequests;
      }

      void setAsyncRequests(CounterTracker asyncRequests) {
         this.asyncRequests = asyncRequests;
      }

      void setTimedOutRequests(CounterTracker timedOutRequests) {
         this.timedOutRequests = timedOutRequests;
      }

      void setBytesSentSummary(DistributionSummaryTracker bytesSentSummary) {
         this.bytesSentSummary = bytesSentSummary;
      }

      void setBytesSentCounter(CounterTracker bytesSentCounter) {
         this.bytesSentCounter = bytesSentCounter;
      }

      DestinationMetrics build(Set<Object> metricsIds, boolean histogramEnabled) {
         assert syncRequests != null;
         assert asyncRequests != null;
         assert timedOutRequests != null;

         IntConsumer bytesSentConsumer;
         if (histogramEnabled) {
            assert bytesSentSummary != null;
            bytesSentConsumer = bytesSentSummary::record;
         } else {
            assert bytesSentCounter != null;
            bytesSentConsumer = bytesSentCounter::increment;
         }

         return new DestinationMetrics(syncRequests, asyncRequests, timedOutRequests, bytesSentConsumer, metricsIds);
      }
   }

   private record DestinationMetrics(TimerTracker syncRequests, CounterTracker asyncRequests,
                                     CounterTracker timedOutRequests, IntConsumer bytesSent, Set<Object> metricsIds) {

      void recordSyncMessage(long durationNanos) {
         syncRequests.update(Duration.ofNanos(durationNanos));
      }

      void incrementBytesSent(int size) {
         bytesSent.accept(size);
      }

      void incrementAsyncRequests() {
         asyncRequests.increment();
      }

      void incrementTimedOutRequests() {
         timedOutRequests.increment();
      }

      void unregister(MetricsRegistry registry) {
         registry.unregisterMetrics(metricsIds);
      }
   }

   private static class RequestTrackerImpl implements RequestTracker {
      private final Address destination;
      final DestinationMetrics metrics;
      final TimeService timeService;
      volatile long sentTimeNanos;
      @GuardedBy("this")
      boolean completed;

      RequestTrackerImpl(Address destination, DestinationMetrics metrics, TimeService timeService) {
         this.destination = destination;
         this.metrics = metrics;
         this.timeService = timeService;
         this.sentTimeNanos = timeService.time();
      }

      @Override
      public final Address destination() {
         return destination;
      }

      @Override
      public synchronized void resetSendTime() {
         if (completed) {
            return;
         }
         sentTimeNanos = timeService.time();
      }

      @Override
      public synchronized void onComplete() {
         if (completed) {
            return;
         }
         metrics.recordSyncMessage(timeService.timeDuration(sentTimeNanos, TimeUnit.NANOSECONDS));
         completed = true;
      }

      @Override
      public synchronized void onTimeout() {
         if (completed) {
            return;
         }
         metrics.incrementTimedOutRequests();
         completed = true;
      }
   }
}
