package org.infinispan.telemetry;

public interface InfinispanTelemetry {

   <T> InfinispanSpan<T> startTraceRequest(String operationName, InfinispanSpanAttributes attributes);

   <T> InfinispanSpan<T> startTraceRequest(String operationName, InfinispanSpanAttributes attributes, InfinispanSpanContext context);

   /**
    * Captures the current telemetry context for later use.
    *
    * @return the current context, or a no-op context if context propagation is not supported
    */
   default InfinispanContext currentContext() {
      return InfinispanContext.NO_OP;
   }

   void setNodeName(String nodeName);
}
