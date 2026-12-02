package com.nebula.nebulaos;

import android.content.Context;

import com.chaquo.python.PyObject;
import com.chaquo.python.Python;
import com.chaquo.python.android.AndroidPlatform;

/** Android 2.0.0 的 Python 计算层：引擎评分、应用目录。 */
public final class PythonBridge {
    private static volatile boolean ready;
    private static PyObject engineModule;
    private static String lastError = "";

    private PythonBridge() {}

    public static synchronized void init(Context context) {
        if (ready) return;
        try {
            if (!Python.isStarted()) {
                Python.start(new AndroidPlatform(context.getApplicationContext()));
            }
            engineModule = Python.getInstance().getModule("nebula_engine");
            // 强制求值一次，避免只加载模块但函数不可用。
            engineModule.callAttr("info").toString();
            ready = true;
        } catch (Throwable t) {
            ready = false;
            lastError = t.getClass().getSimpleName() + ": " + t.getMessage();
        }
    }

    public static boolean isReady() {
        return ready;
    }

    public static String info() {
        if (!ready) return "Python 未启动" + (lastError.isEmpty() ? "" : " · " + lastError);
        try {
            return engineModule.callAttr("info").toString();
        } catch (Throwable t) {
            return "Python 调用失败 · " + t.getClass().getSimpleName();
        }
    }

    public static int score(int engine, int load) {
        if (!ready) return -1;
        try {
            return Integer.parseInt(engineModule.callAttr("score", engine, load).toString());
        } catch (Throwable t) {
            return -1;
        }
    }

    public static String catalog() {
        if (!ready) return "";
        try {
            return engineModule.callAttr("catalog").toString();
        } catch (Throwable t) {
            return "";
        }
    }
}
