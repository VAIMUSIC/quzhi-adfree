package io.github.vaimusic.zqxyadfree;

import android.app.Activity;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;

public class XposedInit implements IXposedHookLoadPackage {
    private static final String APP = "com.klcxkj.zqxy";
    private static boolean sInstalled = false;

    // ao.f 里控制各个广告位的开关（广告位编号 2/5/8/9/18/21/22/... 等含义）
    private static final String[] AD_FLAGS = {
            "A", "C", "D", "a", "d", "e", "f", "g", "h", "i", "j", "k", "l",
            "m", "n", "o", "p", "q", "t", "u", "v", "w", "y"
    };

    // 兜底：即使业务代码又把广告区设成显示，也强行隐藏
    private static final String[] HIDE_IDS = {
            "home_task_adv_layout", "home_activity_rv", "home_tian_mu_layout",
            "home_hz_parent_layout", "home_title_jg_adv_layout", "home_title_jt_adv_layout",
            "task_adv_module_layout", "task_mall_layout"
    };

    @Override
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lpparam) throws Throwable {
        if (!APP.equals(lpparam.packageName)) return;
        log("loaded in " + lpparam.processName);
        tryInstall(lpparam.classLoader, "loadPackage");
        try {
            Class<?> inst = Class.forName("android.app.Instrumentation");
            XposedBridge.hookAllMethods(inst, "callApplicationOnCreate", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args != null && param.args.length > 0 && param.args[0] != null) {
                        tryInstall(param.args[0].getClass().getClassLoader(), "app");
                    }
                }
            });
            XposedBridge.hookAllMethods(inst, "callActivityOnCreate", new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam param) {
                    if (param.args != null && param.args.length > 0 && param.args[0] != null) {
                        tryInstall(param.args[0].getClass().getClassLoader(), "activity");
                    }
                }
            });
            XposedBridge.hookAllMethods(inst, "callActivityOnResume", new XC_MethodHook() {
                @Override protected void afterHookedMethod(MethodHookParam param) {
                    if (param.args != null && param.args.length > 0 && param.args[0] instanceof Activity) {
                        hideAds((Activity) param.args[0]);
                    }
                }
            });
        } catch (Throwable t) {
            log(t);
        }
    }

    private synchronized void tryInstall(ClassLoader cl, String how) {
        if (sInstalled || cl == null) return;
        ClassLoader[] cands = new ClassLoader[] { cl, Thread.currentThread().getContextClassLoader() };
        for (ClassLoader c : cands) {
            if (c == null) continue;
            Class<?> k = null;
            try { k = Class.forName("em.h", false, c); } catch (Throwable ignore) { }
            if (k != null) {
                try {
                    installEmH(k);
                    installOthers(c);
                    sInstalled = true;
                    log("hooks installed (" + how + ") " + c);
                } catch (Throwable t) {
                    log(t);
                }
                return;
            }
        }
    }

    private void installEmH(Class<?> k) {
        // 开屏 ATSplashAd：直接走“无广告”回调，开屏页跳主界面
        XposedBridge.hookAllMethods(k, "E", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (p.args == null || p.args.length != 2) return;
                p.setResult(null);
                skipSplash(p.thisObject);
            }
        });
        // 插屏：K(Activity, gm.f, int) 只回调 loaded
        XposedBridge.hookAllMethods(k, "K", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (p.args == null || p.args.length != 3) return;
                p.setResult(null);
                interstitial(p.args[1], false);
                log("K blocked");
            }
        });
        // 插屏：Q / S 走完整回调保证业务继续
        hookShow(k, "Q");
        hookShow(k, "S");
        // 无业务回调的入口
        noop(k, "L", 1);
        noop(k, "M", 1);
        noop(k, "X", 1);
        noop(k, "Y", 1);
        noop(k, "F", 2);
        noop(k, "P", 3);
        // 激励视频也拦掉
        XposedBridge.hookAllMethods(k, "R", new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (p.args != null && p.args.length == 8) {
                    p.setResult(null);
                    log("R blocked");
                }
            }
        });
    }

    private void installOthers(ClassLoader cl) {
        // 1) 关掉所有广告位功能开关
        try {
            Class<?> f = Class.forName("ao.f", false, cl);
            for (final String name : AD_FLAGS) {
                XposedBridge.hookAllMethods(f, name, new XC_MethodHook() {
                    @Override protected void beforeHookedMethod(MethodHookParam p) {
                        if (p.args != null && p.args.length == 1) p.setResult(false);
                    }
                });
            }
        } catch (Throwable t) { log("ao.f " + t); }

        // 2) 首页 Banner 列表、活动列表返回空
        emptyList(cl, "ao.j", "u");
        emptyList(cl, "ao.j", "s");
        // 3) JGXF 服务广告（首页/我的等标题栏、开赚浮窗）
        noopCls(cl, "ao.y0", "K", 3);
        noopCls(cl, "ao.y0", "L", 3);
        noopCls(cl, "ao.y0", "M", 3);
        emptyAdvChain(cl, "ao.y0", "h", 4);
        // 4) 各广告 SDK 管理器入口
        noopCls(cl, "em.g", "e", 3);        // 天目悬浮
        noopCls(cl, "em.g", "f", 4);
        noopCls(cl, "em.c", "q", 6);        // 聚推 原生广告
        noopCls(cl, "em.c", "m", 6);
        noopCls(cl, "em.c", "r", 7);        // 聚推 文字链
        noopCls(cl, "em.c", "s", 2);        // 聚推 短剧/推荐
        noopCls(cl, "em.c", "t", 1);
        noopCls(cl, "em.c", "o", 3);
        noopCls(cl, "em.b", "f", 5);        // 开赚浮窗（zindex）
        noopCls(cl, "em.k", "e", 2);        // 依凡浮窗
        noopCls(cl, "em.k", "f", 3);
        noopCls(cl, "fm.a", "n", 3);        // 穿山甲 信息流
        noopCls(cl, "fm.a", "o", 2);        // 穿山甲 电商信息流
        noopCls(cl, "fm.a", "s", 2);        // 穿山甲 全屏视频
        noopCls(cl, "fm.a", "t", 2);
        noopCls(cl, "fm.a", "u", 3);
    }

    private void hookShow(Class<?> k, final String name) {
        XposedBridge.hookAllMethods(k, name, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (p.args == null || p.args.length != 2) return;
                p.setResult(null);
                interstitial(p.args[1], true);
                log(name + " blocked");
            }
        });
    }

    private void noop(Class<?> k, final String name, final int argc) {
        XposedBridge.hookAllMethods(k, name, new XC_MethodHook() {
            @Override protected void beforeHookedMethod(MethodHookParam p) {
                if (p.args != null && p.args.length == argc) {
                    p.setResult(null);
                    log(name + " blocked");
                }
            }
        });
    }

    private void noopCls(ClassLoader cl, String cls, final String name, final int argc) {
        try {
            Class<?> c = Class.forName(cls, false, cl);
            XposedBridge.hookAllMethods(c, name, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (p.args != null && p.args.length == argc) {
                        p.setResult(null);
                        log(cls + "." + name + " blocked");
                    }
                }
            });
        } catch (Throwable t) { log(cls + "." + name + " " + t); }
    }

    private void emptyList(ClassLoader cl, String cls, String name) {
        try {
            Class<?> c = Class.forName(cls, false, cl);
            XposedBridge.hookAllMethods(c, name, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (p.args != null && p.args.length == 2) p.setResult(new ArrayList<Object>());
                }
            });
        } catch (Throwable t) { log(cls + "." + name + " " + t); }
    }

    private void emptyAdvChain(ClassLoader cl, String cls, String name, final int argc) {
        try {
            Class<?> c = Class.forName(cls, false, cl);
            XposedBridge.hookAllMethods(c, name, new XC_MethodHook() {
                @Override protected void beforeHookedMethod(MethodHookParam p) {
                    if (p.args != null && p.args.length == argc) p.setResult(new ArrayList<Object>());
                }
            });
        } catch (Throwable t) { log(cls + "." + name + " " + t); }
    }

    private void interstitial(Object listener, boolean full) {
        if (listener == null) return;
        invoke(listener, "onInterstitialAdLoaded");
        if (full) {
            invoke(listener, "onInterstitialAdShow");
            invoke(listener, "onInterstitialAdClose");
        }
    }

    private void skipSplash(Object self) {
        Object l = getField(self, "i");
        if (l != null) {
            invoke(l, "a");
            log("splash skipped");
            return;
        }
        new Handler(Looper.getMainLooper()).postDelayed(new SplashRetry(self), 100L);
    }

    private final class SplashRetry implements Runnable {
        private final Object self;
        private int tries;
        SplashRetry(Object self) { this.self = self; }
        @Override public void run() {
            Object l = getField(self, "i");
            if (l != null) {
                invoke(l, "a");
                log("splash skipped (retry " + tries + ")");
                return;
            }
            if (++tries < 30) new Handler(Looper.getMainLooper()).postDelayed(this, 100L);
        }
    }

    private static void hideAds(final Activity activity) {
        if (activity == null) return;
        final String cn = activity.getClass().getName();
        if (!cn.startsWith("com.klcxkj.")) return;
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() {
                try {
                    for (String name : HIDE_IDS) {
                        int id = activity.getResources().getIdentifier(name, "id", activity.getPackageName());
                        if (id == 0) continue;
                        View v = activity.findViewById(id);
                        if (v != null && v.getVisibility() != View.GONE) {
                            v.setVisibility(View.GONE);
                            log("hidden " + name + " in " + cn);
                        }
                    }
                } catch (Throwable ignore) { }
            }
        });
    }

    private static Object getField(Object o, String name) {
        if (o == null) return null;
        Class<?> c = o.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(o);
            } catch (Throwable ignore) {
                c = c.getSuperclass();
            }
        }
        return null;
    }

    private static void invoke(Object target, String name) {
        if (target == null) return;
        try {
            Method m = findMethod(target.getClass(), name);
            if (m == null) { log("no method " + name + " on " + target.getClass().getName()); return; }
            m.setAccessible(true);
            m.invoke(target);
        } catch (Throwable t) {
            log("invoke " + name + " failed: " + t);
        }
    }

    private static Method findMethod(Class<?> c, String name) {
        while (c != null) {
            try { return c.getDeclaredMethod(name); } catch (Throwable ignore) { c = c.getSuperclass(); }
        }
        return null;
    }

    private static void log(String msg) {
        XposedBridge.log("ZqxyAdFree: " + msg);
    }

    private static void log(Throwable t) {
        XposedBridge.log("ZqxyAdFree error: " + t);
        XposedBridge.log(t);
    }
}
