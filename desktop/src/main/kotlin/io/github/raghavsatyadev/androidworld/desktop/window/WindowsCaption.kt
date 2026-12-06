package io.github.raghavsatyadev.androidworld.desktop.window

import com.sun.jna.Native
import com.sun.jna.Platform
import com.sun.jna.Pointer
import com.sun.jna.Structure
import com.sun.jna.platform.win32.WinDef
import com.sun.jna.platform.win32.WinUser
import com.sun.jna.win32.StdCallLibrary
import com.sun.jna.win32.W32APIOptions
import java.awt.EventQueue
import java.awt.Window
import java.util.concurrent.CopyOnWriteArraySet
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lets the app draw its own title bar on Windows while Windows keeps everything else: the drop
 * shadow, rounded corners, resizing from every edge, dragging, Aero Snap, double-click to maximise,
 * the right-click window menu and the Windows 11 snap layouts flyout over the maximise button.
 *
 * It hooks the window's message handler. `WM_NCCALCSIZE` gives the caption strip to the app (the
 * side and bottom resize borders stay native). `WM_NCHITTEST` reports the app's title bar as the
 * caption and the app's maximise button as `HTMAXBUTTON`, which is what makes Windows show snap
 * layouts there. Windows then sends that button's mouse events as non-client messages, so the hook
 * turns them into [maxButton] hover and press state and calls [onToggleMaximize] on release. The
 * other window buttons, at [buttonsWidthPx] from the right, stay ordinary Compose buttons.
 *
 * AWT draws the content in a child window that covers the whole client area, and Windows asks the
 * child first which part of the window the mouse is on. Each such child is hooked too and answers
 * `HTTRANSPARENT` wherever the frame has a non-client answer, so Windows asks the frame.
 *
 * Jewel's `DecoratedWindow` needs the JetBrains Runtime, so this hooks Win32 directly via JNA.
 */
class WindowsCaption private constructor(private val hwnd: WinDef.HWND) {
    /** Height of the app's title bar, in physical pixels. */
    @Volatile var captionHeightPx = 0

    /** Width of all the app's window buttons at the right end of the title bar, in physical pixels. */
    @Volatile var buttonsWidthPx = 0

    /** The maximise button's span, measured from the window's right edge, in physical pixels. */
    @Volatile var maxButtonFromRightPx = 0..0

    /** Runs on the AWT event thread when the maximise button is clicked. */
    @Volatile var onToggleMaximize: () -> Unit = {}

    private val maxState = MutableStateFlow(MaxButtonState())

    /** Hover and press state of the maximise button, which Compose cannot see. */
    val maxButton: StateFlow<MaxButtonState> = maxState.asStateFlow()

    private var previous: Pointer? = null
    private var trackingLeave = false

    // Kept in a field: JNA callbacks must stay reachable while Windows can call them.
    private val proc = WinUser.WindowProc { window, message, wParam, lParam ->
        handle(window, message, wParam, lParam)
    }

    private val children = CopyOnWriteArraySet<ChildHook>()

    private fun install(): Boolean {
        previous = Api.INSTANCE.SetWindowLongPtr(hwnd, GWLP_WNDPROC, proc)
        if (previous == null) return false
        live += this
        hookChildren()
        // Makes Windows ask for the new client area at once.
        Api.INSTANCE.SetWindowPos(hwnd, null, 0, 0, 0, 0, SWP_FRAME_ONLY)
        return true
    }

    private fun handle(
        window: WinDef.HWND,
        message: Int,
        wParam: WinDef.WPARAM,
        lParam: WinDef.LPARAM,
    ): WinDef.LRESULT {
        val onMax = wParam.toInt() == HTMAXBUTTON
        return when (message) {
            WM_NCCALCSIZE ->
                if (wParam.toLong() != 0L) clientArea(window, wParam, lParam)
                else forward(window, message, wParam, lParam)
            WM_NCHITTEST -> hitTest(window, wParam, lParam)
            WM_NCMOUSEMOVE -> {
                if (onMax) trackLeave()
                setMax(hovered = onMax, pressed = onMax && maxState.value.pressed)
                forward(window, message, wParam, lParam)
            }
            WM_NCMOUSELEAVE -> {
                trackingLeave = false
                setMax(hovered = false, pressed = false)
                forward(window, message, wParam, lParam)
            }
            // Swallowed so Windows does not paint its classic button over the app's own.
            WM_NCLBUTTONDOWN, WM_NCLBUTTONDBLCLK ->
                if (onMax) {
                    setMax(hovered = true, pressed = true)
                    ZERO
                } else {
                    forward(window, message, wParam, lParam)
                }
            WM_NCLBUTTONUP ->
                if (onMax) {
                    val click = maxState.value.pressed
                    setMax(hovered = true, pressed = false)
                    if (click) EventQueue.invokeLater { onToggleMaximize() }
                    ZERO
                } else {
                    forward(window, message, wParam, lParam)
                }
            WM_NCDESTROY -> forward(window, message, wParam, lParam).also { live -= this }
            else -> forward(window, message, wParam, lParam)
        }
    }

    private fun setMax(hovered: Boolean, pressed: Boolean) {
        maxState.value = MaxButtonState(hovered, pressed)
    }

    /** Asks Windows for `WM_NCMOUSELEAVE` once the mouse leaves the non-client area. */
    private fun trackLeave() {
        if (trackingLeave) return
        val track = TrackMouseEventArgs().apply {
            cbSize = size()
            dwFlags = TME_LEAVE or TME_NONCLIENT
            hwndTrack = hwnd
        }
        trackingLeave = Api.INSTANCE.TrackMouseEvent(track)
    }

    /** Hooks the direct children AWT made on this window's thread. */
    private fun hookChildren() {
        val thread = Api.INSTANCE.GetWindowThreadProcessId(hwnd, null)
        val found = mutableListOf<WinDef.HWND>()
        Api.INSTANCE.EnumChildWindows(
            hwnd,
            { child, _ ->
                if (Api.INSTANCE.GetParent(child) == hwnd &&
                    Api.INSTANCE.GetWindowThreadProcessId(child, null) == thread
                ) {
                    found += child
                }
                true
            },
            null,
        )
        found.forEach { child -> ChildHook(child).takeIf { it.install() }?.let(children::add) }
    }

    /** Sends the child's title-bar, maximise-button and resize points on to the frame. */
    private inner class ChildHook(private val child: WinDef.HWND) {
        private var previous: Pointer? = null

        private val proc = WinUser.WindowProc { window, message, wParam, lParam ->
            when (message) {
                WM_NCHITTEST ->
                    if (hitTest(hwnd, wParam, lParam).toInt() != HTCLIENT) {
                        WinDef.LRESULT(HTTRANSPARENT.toLong())
                    } else {
                        forward(window, message, wParam, lParam)
                    }
                WM_NCDESTROY -> forward(window, message, wParam, lParam).also { children -= this }
                else -> forward(window, message, wParam, lParam)
            }
        }

        fun install(): Boolean {
            previous = Api.INSTANCE.SetWindowLongPtr(child, GWLP_WNDPROC, proc)
            return previous != null
        }

        private fun forward(
            window: WinDef.HWND,
            message: Int,
            wParam: WinDef.WPARAM,
            lParam: WinDef.LPARAM,
        ): WinDef.LRESULT = Api.INSTANCE.CallWindowProc(previous!!, window, message, wParam, lParam)
    }

    /** The default client area, but reaching up to the window's top edge. */
    private fun clientArea(
        window: WinDef.HWND,
        wParam: WinDef.WPARAM,
        lParam: WinDef.LPARAM,
    ): WinDef.LRESULT {
        // The first RECT of NCCALCSIZE_PARAMS: left, top, right, bottom.
        val rect = Pointer(lParam.toLong())
        val top = rect.getInt(4)
        val result = forward(window, WM_NCCALCSIZE, wParam, lParam)
        // A maximised window hangs its resize border off the screen; keep the content on screen.
        rect.setInt(4, if (Api.INSTANCE.IsZoomed(window)) top + frameHeight(window) else top)
        return result
    }

    private fun hitTest(
        window: WinDef.HWND,
        wParam: WinDef.WPARAM,
        lParam: WinDef.LPARAM,
    ): WinDef.LRESULT {
        val native = forward(window, WM_NCHITTEST, wParam, lParam)
        if (native.toInt() != HTCLIENT) return native
        val point = WinDef.POINT(
            lParam.toInt().toShort().toInt(),
            (lParam.toInt() shr Short.SIZE_BITS).toShort().toInt(),
        )
        Api.INSTANCE.ScreenToClient(window, point)
        val client = WinDef.RECT()
        Api.INSTANCE.GetClientRect(window, client)
        val frame = frameHeight(window)
        val fromRight = client.right - 1 - point.x
        val code = when {
            !Api.INSTANCE.IsZoomed(window) && point.y < frame -> when {
                point.x < frame -> HTTOPLEFT
                point.x >= client.right - frame -> HTTOPRIGHT
                else -> HTTOP
            }
            point.y >= captionHeightPx -> HTCLIENT
            fromRight in maxButtonFromRightPx -> HTMAXBUTTON
            fromRight >= buttonsWidthPx -> HTCAPTION
            else -> HTCLIENT
        }
        return WinDef.LRESULT(code.toLong())
    }

    private fun frameHeight(window: WinDef.HWND): Int {
        val dpi = Api.INSTANCE.GetDpiForWindow(window)
        return Api.INSTANCE.GetSystemMetricsForDpi(SM_CYFRAME, dpi) +
            Api.INSTANCE.GetSystemMetricsForDpi(SM_CXPADDEDBORDER, dpi)
    }

    private fun forward(
        window: WinDef.HWND,
        message: Int,
        wParam: WinDef.WPARAM,
        lParam: WinDef.LPARAM,
    ): WinDef.LRESULT = Api.INSTANCE.CallWindowProc(previous!!, window, message, wParam, lParam)

    /** Minimises the window through `WM_SYSCOMMAND`, so Windows plays its own animation. */
    fun minimize() = sysCommand(SC_MINIMIZE)

    /** Maximises or restores the window through `WM_SYSCOMMAND`, with the system animation. */
    fun toggleMaximize() = sysCommand(if (Api.INSTANCE.IsZoomed(hwnd)) SC_RESTORE else SC_MAXIMIZE)

    private fun sysCommand(command: Int) {
        Api.INSTANCE.PostMessage(hwnd, WM_SYSCOMMAND, WinDef.WPARAM(command.toLong()), WinDef.LPARAM(0))
    }

    /** Hover and press state of the maximise button. */
    data class MaxButtonState(val hovered: Boolean = false, val pressed: Boolean = false)

    @Suppress("unused", "PropertyName")
    @Structure.FieldOrder("cbSize", "dwFlags", "hwndTrack", "dwHoverTime")
    class TrackMouseEventArgs : Structure() {
        @JvmField var cbSize = 0
        @JvmField var dwFlags = 0
        @JvmField var hwndTrack: WinDef.HWND? = null
        @JvmField var dwHoverTime = 0
    }

    @Suppress("FunctionName")
    private interface Api : StdCallLibrary {
        fun SetWindowLongPtr(window: WinDef.HWND, index: Int, proc: WinUser.WindowProc): Pointer?

        fun CallWindowProc(
            previous: Pointer,
            window: WinDef.HWND,
            message: Int,
            wParam: WinDef.WPARAM,
            lParam: WinDef.LPARAM,
        ): WinDef.LRESULT

        fun SetWindowPos(
            window: WinDef.HWND,
            after: WinDef.HWND?,
            x: Int,
            y: Int,
            width: Int,
            height: Int,
            flags: Int,
        ): Boolean

        fun IsZoomed(window: WinDef.HWND): Boolean

        fun EnumChildWindows(parent: WinDef.HWND, callback: WinUser.WNDENUMPROC, data: Pointer?): Boolean

        fun GetParent(window: WinDef.HWND): WinDef.HWND?

        fun GetWindowThreadProcessId(window: WinDef.HWND, process: Pointer?): Int

        fun ScreenToClient(window: WinDef.HWND, point: WinDef.POINT): Boolean

        fun GetClientRect(window: WinDef.HWND, rect: WinDef.RECT): Boolean

        fun GetDpiForWindow(window: WinDef.HWND): Int

        fun GetSystemMetricsForDpi(index: Int, dpi: Int): Int

        fun TrackMouseEvent(track: TrackMouseEventArgs): Boolean

        fun PostMessage(window: WinDef.HWND, message: Int, wParam: WinDef.WPARAM, lParam: WinDef.LPARAM): Boolean

        companion object {
            val INSTANCE: Api = Native.load("user32", Api::class.java, W32APIOptions.DEFAULT_OPTIONS)
        }
    }

    companion object {
        /** Hooked windows; keeps each hook reachable until its window is destroyed. */
        private val live = CopyOnWriteArraySet<WindowsCaption>()

        /**
         * Hooks [window], which must be displayable. Returns `null` off Windows or when the hook
         * fails; the window then keeps the system title bar.
         */
        fun install(window: Window): WindowsCaption? {
            if (!Platform.isWindows() || !window.isDisplayable) return null
            return try {
                val hwnd = WinDef.HWND(Native.getWindowPointer(window))
                WindowsCaption(hwnd).takeIf { it.install() }
            } catch (e: Throwable) {
                System.err.println("Could not draw the app's own title bar: $e")
                null
            }
        }

        private val ZERO = WinDef.LRESULT(0)
        private const val GWLP_WNDPROC = -4
        private const val WM_NCDESTROY = 0x0082
        private const val WM_NCCALCSIZE = 0x0083
        private const val WM_NCHITTEST = 0x0084
        private const val WM_NCMOUSEMOVE = 0x00A0
        private const val WM_NCLBUTTONDOWN = 0x00A1
        private const val WM_NCLBUTTONUP = 0x00A2
        private const val WM_NCLBUTTONDBLCLK = 0x00A3
        private const val WM_NCMOUSELEAVE = 0x02A2
        private const val WM_SYSCOMMAND = 0x0112
        private const val SC_MINIMIZE = 0xF020
        private const val SC_MAXIMIZE = 0xF030
        private const val SC_RESTORE = 0xF120
        private const val TME_LEAVE = 0x0002
        private const val TME_NONCLIENT = 0x0010
        private const val HTTRANSPARENT = -1
        private const val HTCLIENT = 1
        private const val HTCAPTION = 2
        private const val HTMAXBUTTON = 9
        private const val HTTOP = 12
        private const val HTTOPLEFT = 13
        private const val HTTOPRIGHT = 14
        private const val SM_CYFRAME = 33
        private const val SM_CXPADDEDBORDER = 92
        private const val SWP_FRAME_ONLY = 0x0001 or 0x0002 or 0x0004 or 0x0010 or 0x0020
    }
}
