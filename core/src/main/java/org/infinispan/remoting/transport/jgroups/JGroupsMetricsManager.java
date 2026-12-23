package org.infinispan.remoting.transport.jgroups;

import org.jgroups.JChannel;

/**
 * Registers and unregisters metrics for JGroups protocols.
 */
public interface JGroupsMetricsManager {

   /**
    * Registers metrics for a {@link JChannel}.
    *
    * @param channel       The {@link JChannel} instance.
    * @param isMainChannel Set to {@code true} if this is the main channel (the cluster channel, not cross-site).
    */
   void onChannelConnected(JChannel channel, boolean isMainChannel);

   /**
    * Unregisters metrics for a {@link JChannel}.
    *
    * @param channel The {@link JChannel} instance.
    */
   void onChannelDisconnected(JChannel channel);

}
