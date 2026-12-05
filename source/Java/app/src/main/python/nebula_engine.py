"""星云 OS Android 4.0.0 Python 引擎层。

这一层不负责绘制，只提供可由 Java 直接调用的纯计算与目录数据：
- 五档引擎的实时评分
- 应用目录的版本化清单
"""

ENGINE_NAMES = [
    "NebulaCore 轻核引擎",
    "NebulaCore 流光引擎",
    "NebulaCore 静海引擎",
    "NebulaCore 极光引擎",
    "NebulaCore 星云引擎",
]

ENGINE_BASE = [56, 72, 78, 88, 95]


def score(engine, load):
    """返回 0–100 的引擎评分。load 为 0–100 的设备负载。"""
    try:
        engine = max(0, min(4, int(engine)))
        load = max(0, min(100, int(load)))
    except Exception:
        return -1
    # 高级引擎在低负载下更稳定；低阶引擎在高负载下掉分更明显。
    penalty = max(0, (load - 35) // 5)
    if engine <= 1:
        penalty *= 2
    elif engine == 2:
        penalty = int(penalty * 1.4)
    return max(0, min(100, ENGINE_BASE[engine] - penalty))


def info():
    return "Python 3.10 · 引擎评分与目录层已接管"


def catalog():
    return "\n".join([
        "此电脑", "应用商店", "个性化中心", "关于系统", "扫雷",
        "计算器", "记事本", "画板", "设置", "账户设置",
        "回收站", "相机", "浏览器", "星云安全管家",
    ])
