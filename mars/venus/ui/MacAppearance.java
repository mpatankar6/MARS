package mars.venus.ui;

import static java.lang.foreign.ValueLayout.ADDRESS;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.invoke.MethodHandle;

/**
 * Asks AppKit which appearance this application is using. The AppleInterfaceStyle default
 * is no substitute: it stays empty when macOS is set to switch automatically.
 */
@SuppressWarnings("restricted")
final class MacAppearance {
   private static final Linker LINKER = Linker.nativeLinker();
   private static final SymbolLookup OBJC = SymbolLookup.libraryLookup("/usr/lib/libobjc.A.dylib", Arena.global());
   private static final FunctionDescriptor ONE = FunctionDescriptor.of(ADDRESS, ADDRESS);
   private static final MethodHandle GET_CLASS = function("objc_getClass", ONE);
   private static final MethodHandle SELECTOR = function("sel_registerName", ONE);
   private static final MethodHandle SEND = function("objc_msgSend", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS));
   private static final MethodHandle PUSH_POOL = function("objc_autoreleasePoolPush", FunctionDescriptor.of(ADDRESS));
   private static final MethodHandle POP_POOL = function("objc_autoreleasePoolPop", FunctionDescriptor.ofVoid(ADDRESS));

   private MacAppearance() {
   }

   static boolean isDark() {
      try (Arena arena = Arena.ofConfined()) {
         MemorySegment pool = (MemorySegment) PUSH_POOL.invokeExact();
         try {
            MemorySegment type = (MemorySegment) GET_CLASS.invokeExact(arena.allocateFrom("NSApplication"));
            MemorySegment application = send(arena, type, "sharedApplication");
            MemorySegment name = send(arena, send(arena, application, "effectiveAppearance"), "name");
            MemorySegment text = send(arena, name, "UTF8String");
            return text.address() != 0 && text.reinterpret(Long.MAX_VALUE).getString(0).contains("Dark");
         }
         finally {
            POP_POOL.invokeExact(pool);
         }
      }
      catch (Throwable e) {
         throw new IllegalStateException("AppKit would not say which appearance is in use", e);
      }
   }

   /** Sends a message that takes nothing and returns a pointer. Messages to nil return nil. */
   private static MemorySegment send(Arena arena, MemorySegment receiver, String message) throws Throwable {
      MemorySegment selector = (MemorySegment) SELECTOR.invokeExact(arena.allocateFrom(message));
      return (MemorySegment) SEND.invokeExact(receiver, selector);
   }

   private static MethodHandle function(String name, FunctionDescriptor type) {
      return LINKER.downcallHandle(OBJC.findOrThrow(name), type);
   }
}
