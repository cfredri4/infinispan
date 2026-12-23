package org.infinispan.remoting.transport;

/**
 * An empty implementation of {@link TransportMetricsManager}.
 * <p>
 * All methods are no-op except for {@link #trackRequest(Address)} which returns an instance of
 * {@link NoOpRequestTracker}.
 *
 * @see NoOpRequestTracker
 */
public final class NoOpTransportMetricsManager implements TransportMetricsManager {

   public static final TransportMetricsManager INSTANCE = new NoOpTransportMetricsManager();

   private NoOpTransportMetricsManager() {
   }

   @Override
   public RequestTracker trackRequest(Address destination) {
      return new NoOpRequestTracker(destination);
   }

   @Override
   public void recordMessageSent(Address destination, int bytesSent, boolean async) {
      //no-op
   }

   @Override
   public void onTransportConnected(String nodeName, String clusterName) {
      //no-op
   }

   @Override
   public void onTransportDisconnected() {
      //no-op
   }

}
