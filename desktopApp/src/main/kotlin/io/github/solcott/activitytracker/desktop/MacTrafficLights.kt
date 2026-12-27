package io.github.solcott.activitytracker.desktop

import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.SymbolLookup
import java.lang.foreign.ValueLayout.ADDRESS
import java.lang.foreign.ValueLayout.JAVA_LONG
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.util.concurrent.ConcurrentLinkedQueue
import javax.swing.SwingUtilities

/**
 * Moves macOS's traffic lights into the shell's toolbar row, inside the dusk panel (ui/desktop-window), and back to the title bar's row for
 * a page with none. AppKit lays them out itself: an empty toolbar in the unified style makes the title bar as tall as the shell's toolbar,
 * and the lights sit centred in it, inset from the window's corner, through resizes and full screen. OpenJDK has no property for it, so
 * this calls AppKit through the JDK's foreign function API (no library), on AppKit's main thread. Nothing happens off macOS or if any step
 * fails: the lights then stay in the title bar's row.
 */
object MacTrafficLights {
    /**
     * Puts the lights of the window titled [title] in the toolbar's row ([inset]) or the title bar's. Matched by title, since AWT doesn't
     * expose its NSWindow; the app has one window.
     */
    fun place(title: String, inset: Boolean) {
        if (!isMac) return
        val appKit = appKit ?: return
        pending.add {
            val _ = runCatching { appKit.place(title, inset) }
        }
        val _ = runCatching { appKit.dispatchMain() }
    }

    /**
     * Takes the toolbar off the window titled [title], then runs [then] on AWT's event thread. Closing the window with the toolbar on
     * crashes Skiko's Metal renderer as it tears down, so the window closes only after this.
     */
    fun beforeClose(title: String, then: () -> Unit) {
        val appKit = if (isMac) appKit else null
        if (appKit == null) {
            then()
            return
        }
        pending.add {
            val _ = runCatching { appKit.place(title, inset = false) }
            SwingUtilities.invokeLater(then)
        }
        if (runCatching { appKit.dispatchMain() }.isFailure) then()
    }

    private val pending = ConcurrentLinkedQueue<() -> Unit>()

    private val appKit: AppKit? by lazy { runCatching { AppKit(pending) }.getOrNull() }
}

/** The Objective-C runtime and libdispatch calls [MacTrafficLights] makes. */
private class AppKit(private val pending: ConcurrentLinkedQueue<() -> Unit>) {
    private val linker = Linker.nativeLinker()
    private val objc = SymbolLookup.libraryLookup("/usr/lib/libobjc.A.dylib", Arena.global())
    private val system = linker.defaultLookup()

    private fun objcFunction(name: String, descriptor: FunctionDescriptor): MethodHandle =
        linker.downcallHandle(objc.find(name).orElseThrow(), descriptor)

    private val getClass = objcFunction("objc_getClass", FunctionDescriptor.of(ADDRESS, ADDRESS))
    private val selector = objcFunction("sel_registerName", FunctionDescriptor.of(ADDRESS, ADDRESS))
    private val send = objcFunction("objc_msgSend", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS))
    private val sendObject = objcFunction("objc_msgSend", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, ADDRESS))
    private val sendLong = objcFunction("objc_msgSend", FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS, JAVA_LONG))
    private val sendForLong = objcFunction("objc_msgSend", FunctionDescriptor.of(JAVA_LONG, ADDRESS, ADDRESS))

    private val dispatchAsync =
        linker.downcallHandle(system.find("dispatch_async_f").orElseThrow(), FunctionDescriptor.ofVoid(ADDRESS, ADDRESS, ADDRESS))
    private val mainQueue = system.find("_dispatch_main_q").orElseThrow()

    /** Runs what's pending, called by libdispatch on AppKit's main thread. */
    @Suppress("unused") // Called through the upcall stub.
    fun drain(context: MemorySegment) {
        while (true) (pending.poll() ?: return).invoke()
    }

    private val drainStub =
        linker.upcallStub(
            MethodHandles.lookup()
                .findVirtual(AppKit::class.java, "drain", MethodType.methodType(Void.TYPE, MemorySegment::class.java))
                .bindTo(this),
            FunctionDescriptor.ofVoid(ADDRESS),
            Arena.global(),
        )

    /** Asks AppKit's main thread to run what's pending. */
    fun dispatchMain() {
        dispatchAsync.invokeWithArguments(mainQueue, MemorySegment.NULL, drainStub)
    }

    /** On the main thread: gives the window titled [title] an empty unified toolbar ([inset]) or none. */
    fun place(title: String, inset: Boolean) {
        val window = windowTitled(title) ?: return
        if (inset) {
            if (call(window, "toolbar") != MemorySegment.NULL) return
            val toolbar = call(call(classNamed("NSToolbar"), "alloc"), "initWithIdentifier:", string(TOOLBAR_ID))
            callLong(window, "setToolbarStyle:", TOOLBAR_STYLE_UNIFIED)
            callLong(window, "setTitlebarSeparatorStyle:", SEPARATOR_NONE)
            call(window, "setToolbar:", toolbar)
            call(toolbar, "release")
        } else {
            call(window, "setToolbar:", MemorySegment.NULL)
        }
    }

    private fun windowTitled(title: String): MemorySegment? {
        val windows = call(call(classNamed("NSApplication"), "sharedApplication"), "windows")
        val count = sendForLong.invokeWithArguments(windows, sel("count")) as Long
        return (0 until count)
            .map { callLong(windows, "objectAtIndex:", it) }
            .firstOrNull { window ->
                val text = call(call(window, "title"), "UTF8String")
                text != MemorySegment.NULL && text.reinterpret(Long.MAX_VALUE).getString(0) == title
            }
    }

    private fun classNamed(name: String): MemorySegment =
        Arena.ofConfined().use { getClass.invokeWithArguments(it.allocateFrom(name)) as MemorySegment }

    private fun sel(name: String): MemorySegment =
        Arena.ofConfined().use { selector.invokeWithArguments(it.allocateFrom(name)) as MemorySegment }

    private fun string(text: String): MemorySegment =
        Arena.ofConfined().use { call(classNamed("NSString"), "stringWithUTF8String:", it.allocateFrom(text)) }

    private fun call(target: MemorySegment, name: String): MemorySegment = send.invokeWithArguments(target, sel(name)) as MemorySegment

    private fun call(target: MemorySegment, name: String, argument: MemorySegment): MemorySegment =
        sendObject.invokeWithArguments(target, sel(name), argument) as MemorySegment

    private fun callLong(target: MemorySegment, name: String, argument: Long): MemorySegment =
        sendLong.invokeWithArguments(target, sel(name), argument) as MemorySegment

    private companion object {
        const val TOOLBAR_ID = "io.github.solcott.activitytracker.toolbar"
        /** NSWindowToolbarStyleUnified: the title bar and toolbar as one row, the shell's toolbar height. */
        const val TOOLBAR_STYLE_UNIFIED = 3L
        /** NSTitlebarSeparatorStyleNone. */
        const val SEPARATOR_NONE = 1L
    }
}
