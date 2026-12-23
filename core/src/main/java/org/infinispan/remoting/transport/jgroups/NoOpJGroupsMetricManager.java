package org.infinispan.remoting.transport.jgroups;

import org.jgroups.JChannel;

/**
 * An empty implementation of {@link JGroupsMetricsManager}.
 */
public final class NoOpJGroupsMetricManager implements JGroupsMetricsManager {

   public static final JGroupsMetricsManager INSTANCE = new NoOpJGroupsMetricManager();

   private NoOpJGroupsMetricManager() {
   }

   @Override
   public void onChannelConnected(JChannel channel, boolean isMainChannel) {
      //no-op
   }

   @Override
   public void onChannelDisconnected(JChannel channel) {
      //no-op
   }

}
