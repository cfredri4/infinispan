package org.infinispan.remoting.inboundhandler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.infinispan.commands.remote.CacheRpcCommand;
import org.infinispan.remoting.responses.CacheNotFoundResponse;
import org.infinispan.remoting.responses.ExceptionResponse;
import org.infinispan.remoting.responses.Response;
import org.infinispan.remoting.responses.SuccessfulResponse;
import org.infinispan.telemetry.InfinispanContext;
import org.infinispan.telemetry.InfinispanScope;
import org.infinispan.telemetry.impl.DisabledInfinispanTelemetry;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("unit")
public class BaseBlockingRunnableTest {

   @ParameterizedTest
   @ValueSource(booleans = {false, true})
   public void testContextPropagation(boolean failCommand) throws Throwable {
      var telemetry = new TestTelemetry();
      var handler = mock(BasePerCacheInboundInvocationHandler.class);
      handler.telemetryService = telemetry;
      var command = mock(CacheRpcCommand.class);
      var beforeStage = new CompletableFuture<CacheNotFoundResponse>();
      var commandFuture = new CompletableFuture<Response>();
      var beforeContext = new AtomicReference<String>();
      var invocationContext = new AtomicReference<String>();
      var completionContext = new AtomicReference<String>();
      var replyContext = new AtomicReference<String>();
      var replyResponse = new AtomicReference<Response>();

      when(handler.invokeCommand(command)).thenAnswer(invocation -> {
         invocationContext.set(telemetry.context.get());
         return commandFuture;
      });

      Reply reply = response -> {
         replyContext.set(telemetry.context.get());
         replyResponse.set(response);
      };
      BaseBlockingRunnable runnable;
      try (var scope = telemetry.makeCurrent("command")) {
         runnable = new BaseBlockingRunnable(handler, command, reply, false) {
            @Override
            public boolean isReady() {
               return true;
            }

            @Override
            protected CompletionStage<CacheNotFoundResponse> beforeInvoke() {
               beforeContext.set(telemetry.context.get());
               return beforeStage;
            }

            @Override
            protected void afterInvoke() {
               completionContext.set(telemetry.context.get());
            }

            @Override
            protected void onException(Throwable throwable) {
               completionContext.set(telemetry.context.get());
            }
         };
      }
      assertNull(telemetry.context.get());

      var executor = Executors.newSingleThreadExecutor();
      try {
         executor.submit(() -> {
            try (var scope = telemetry.makeCurrent("worker")) {
               runnable.run();
               assertEquals("worker", telemetry.context.get());
            }
         }).get(10, TimeUnit.SECONDS);
      } finally {
         executor.shutdownNow();
      }
      assertEquals("command", beforeContext.get());
      assertNull(invocationContext.get());

      try (var scope = telemetry.makeCurrent("topology")) {
         beforeStage.complete(null);
         assertEquals("topology", telemetry.context.get());
      }
      assertEquals("command", invocationContext.get());
      assertNull(replyContext.get());

      try (var scope = telemetry.makeCurrent("completion")) {
         if (failCommand) {
            commandFuture.completeExceptionally(new IllegalStateException("Command failed"));
         } else {
            commandFuture.complete(SuccessfulResponse.SUCCESSFUL_EMPTY_RESPONSE);
         }
         assertEquals("completion", telemetry.context.get());
      }
      assertEquals("command", completionContext.get());
      assertEquals("command", replyContext.get());
      if (failCommand) {
         assertInstanceOf(ExceptionResponse.class, replyResponse.get());
      } else {
         assertSame(SuccessfulResponse.SUCCESSFUL_EMPTY_RESPONSE, replyResponse.get());
      }
      assertNull(telemetry.context.get());
   }

   private static class TestTelemetry extends DisabledInfinispanTelemetry {
      private final ThreadLocal<String> context = new ThreadLocal<>();

      @Override
      public InfinispanContext currentContext() {
         String captured = context.get();
         return () -> makeCurrent(captured);
      }

      InfinispanScope makeCurrent(String value) {
         String previous = context.get();
         setContext(value);
         return () -> setContext(previous);
      }

      private void setContext(String value) {
         if (value == null) {
            context.remove();
         } else {
            context.set(value);
         }
      }
   }
}
