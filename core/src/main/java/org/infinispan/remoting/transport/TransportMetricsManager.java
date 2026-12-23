package org.infinispan.remoting.transport;

/**
 * Collects per-destination transport metrics, including request latency and bytes sent.
 */
public interface TransportMetricsManager {

   /**
    * Track the latency for a synchronous request.
    *
    * @param destination The destination address. Cannot be null.
    * @return A {@link RequestTracker} implementation with the send time already set.
    */
   RequestTracker trackRequest(Address destination);

   /**
    * Records a message sent to a {@code destination}.
    * <p>
    * Updates the bytes sent and, if it is an async message, the async counter.
    *
    * @param destination The destination address. Cannot be null.
    * @param bytesSent   The number of bytes sent in the message.
    * @param async       Set to {@code true} if the message is asynchronous.
    */
   void recordMessageSent(Address destination, int bytesSent, boolean async);

   /**
    * Initializes metric registration for the local node and cluster.
    *
    * @param nodeName    The local node name.
    * @param clusterName The cluster name.
    */
   void onTransportConnected(String nodeName, String clusterName);

   /**
    * Stops registering new per-destination metrics for the disconnected transport.
    */
   void onTransportDisconnected();

}
