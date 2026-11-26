package io.github.cpearl0.afkpause.client.platform;

import com.mojang.logging.LogUtils;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.Structure;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.User32;
import com.sun.jna.platform.win32.WinDef.HICON;
import com.sun.jna.platform.win32.WinDef.HINSTANCE;
import com.sun.jna.platform.win32.WinDef.HWND;
import com.sun.jna.platform.win32.WinDef.LPARAM;
import com.sun.jna.platform.win32.WinDef.LRESULT;
import com.sun.jna.platform.win32.WinDef.WPARAM;
import com.sun.jna.platform.win32.WinUser;
import com.sun.jna.win32.StdCallLibrary;
import java.lang.ref.Reference;
import org.slf4j.Logger;

/** Uses the Windows notification area without starting AWT in the game process. */
public final class WindowsTray implements AutoCloseable {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int TRAY_CALLBACK = 0x8001;
    private static final int WM_LBUTTONDBLCLK = 0x0203;
    private static final int NIM_ADD = 0;
    private static final int NIM_DELETE = 2;
    private static final int NIF_MESSAGE_ICON_TIP = 7;
    private static final int IDI_APPLICATION = 32512;

    public interface Shell extends StdCallLibrary {
        boolean Shell_NotifyIconW(int operation, IconData data);
    }

    public interface Icons extends StdCallLibrary {
        HICON LoadIconW(HINSTANCE instance, Pointer resource);
    }

    @Structure.FieldOrder({"size", "window", "id", "flags", "message", "icon", "tip"})
    public static class IconData extends Structure {
        public int size;
        public HWND window;
        public int id;
        public int flags;
        public int message;
        public HICON icon;
        public char[] tip = new char[64];
    }

    private final Runnable restore;
    private final String tooltip;
    private volatile HWND window;
    private volatile boolean closed;

    private WindowsTray(Runnable restore, String tooltip) {
        this.restore = restore;
        this.tooltip = tooltip;
    }

    public static WindowsTray open(Runnable restore, String tooltip) {
        if (!Platform.isWindows()) return null;

        WindowsTray tray = new WindowsTray(restore, tooltip);
        Thread worker = new Thread(tray::run, "AFK Pause tray");
        worker.setDaemon(true);
        worker.start();
        return tray;
    }

    private void run() {
        try {
            messageLoop();
        } catch (RuntimeException | LinkageError error) {
            LOGGER.warn("AFK Pause tray unavailable. Restore Minecraft from the taskbar.", error);
        }
    }

    private void messageLoop() {
        User32 user = User32.INSTANCE;
        Shell shell = Native.load("shell32", Shell.class);
        HINSTANCE instance = Kernel32.INSTANCE.GetModuleHandle(null);
        String className = "AfkPauseTray" + Thread.currentThread().getId();
        WinUser.WNDCLASSEX windowClass = new WinUser.WNDCLASSEX();
        windowClass.cbSize = windowClass.size();
        windowClass.hInstance = instance;
        windowClass.lpszClassName = className;
        windowClass.lpfnWndProc = (WinUser.WindowProc) (handle, message, wParam, lParam) -> {
            if (message == TRAY_CALLBACK && lParam.intValue() == WM_LBUTTONDBLCLK) {
                if (!closed) restore.run();
                return new LRESULT(0);
            }
            if (message == WinUser.WM_CLOSE) {
                user.PostQuitMessage(0);
                return new LRESULT(0);
            }
            return user.DefWindowProc(handle, message, wParam, lParam);
        };
        if (user.RegisterClassEx(windowClass).intValue() == 0) {
            throw new IllegalStateException("Could not register the tray window");
        }

        IconData icon = new IconData();
        boolean added = false;
        try {
            if (closed) return;
            HWND handle = user.CreateWindowEx(0, className, className, 0, 0, 0, 0, 0, null, null, instance, null);
            if (handle == null) throw new IllegalStateException("Could not create the tray window");
            window = handle;
            if (closed) return;

            icon.size = icon.size();
            icon.window = handle;
            icon.id = 1;
            icon.flags = NIF_MESSAGE_ICON_TIP;
            icon.message = TRAY_CALLBACK;
            icon.icon = Native.load("user32", Icons.class).LoadIconW(null, Pointer.createConstant(IDI_APPLICATION));
            tooltip.getChars(0, Math.min(tooltip.length(), icon.tip.length - 1), icon.tip, 0);
            added = shell.Shell_NotifyIconW(NIM_ADD, icon);
            if (!added) throw new IllegalStateException("Could not add the tray icon");

            var message = new WinUser.MSG();
            while (!closed && user.GetMessage(message, null, 0, 0) > 0) {
                user.TranslateMessage(message);
                user.DispatchMessage(message);
            }
        } finally {
            if (added) shell.Shell_NotifyIconW(NIM_DELETE, icon);
            HWND handle = window;
            window = null;
            if (handle != null) user.DestroyWindow(handle);
            user.UnregisterClass(className, instance);
            Reference.reachabilityFence(windowClass);
        }
    }

    @Override
    public void close() {
        closed = true;
        HWND handle = window;
        if (handle == null) return;
        try {
            User32.INSTANCE.PostMessage(handle, WinUser.WM_CLOSE, new WPARAM(0), new LPARAM(0));
        } catch (RuntimeException | LinkageError error) {
            LOGGER.warn("AFK Pause could not close the tray window.", error);
        }
    }
}
