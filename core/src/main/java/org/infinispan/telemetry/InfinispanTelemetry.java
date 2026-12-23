package org.infinispan.telemetry;

public interface InfinispanTelemetry {

   /**
    * @return Whether this telemetry service is enabled.
    */
   default boolean isEnabled() {
      return true;
   }

   <T> InfinispanSpan<T> startTraceRequest(String operationName, InfinispanSpanAttributes attributes);

   <T> InfinispanSpan<T> startTraceRequest(String operationName, InfinispanSpanAttributes attributes, InfinispanSpanContext context);

   void setNodeName(String nodeName);
}
