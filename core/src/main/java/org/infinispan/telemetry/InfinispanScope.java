package org.infinispan.telemetry;

/**
 * An active telemetry context that restores the previous context when closed.
 */
@FunctionalInterface
public interface InfinispanScope extends SafeAutoClosable {

   InfinispanScope NO_OP = () -> {};
}
