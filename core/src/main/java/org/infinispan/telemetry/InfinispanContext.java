package org.infinispan.telemetry;

/**
 * A captured telemetry context that can be restored on another thread.
 */
@FunctionalInterface
public interface InfinispanContext {

   InfinispanContext NO_OP = () -> InfinispanScope.NO_OP;

   /**
    * Makes this context current on the calling thread.
    *
    * @return the scope to close on the same thread to restore the previous context
    */
   InfinispanScope makeCurrent();
}
