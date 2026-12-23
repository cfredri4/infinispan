package org.infinispan.telemetry;

/**
 * An {@link AutoCloseable} that does not throw checked exceptions when closed.
 *
 * @deprecated Use {@link InfinispanScope} instead.
 */
@Deprecated
public interface SafeAutoClosable extends AutoCloseable {

   @Override
   void close();

}
