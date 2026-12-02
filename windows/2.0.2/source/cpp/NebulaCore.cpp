// 星云 OS 2.0.0 Windows 原生核心
// 目标：x86_64-w64-mingw32，导出纯 C ABI，供 C# P/Invoke 调用。
#ifdef _WIN32
#define NEBULA_EXPORT __declspec(dllexport)
#else
#define NEBULA_EXPORT __attribute__((visibility("default")))
#endif

extern "C" {

NEBULA_EXPORT const char* nebula_version() {
    return "2.0.0";
}

// 五档引擎评分：0=微光, 1=流光, 2=星轨, 3=深空, 4=奇点
NEBULA_EXPORT int nebula_engine_score(int engine, int load) {
    static const int base[5] = { 56, 68, 79, 90, 98 };
    static const int cost[5] = { 2, 3, 5, 7, 9 };
    if (engine < 0) engine = 0;
    if (engine > 4) engine = 4;
    if (load < 0) load = 0;
    if (load > 100) load = 100;
    int score = base[engine] - (cost[engine] * load) / 100;
    if (score < 1) score = 1;
    if (score > 100) score = 100;
    return score;
}

// 简单 FNV-1a，用于桌面状态校验，不用于密码学。
NEBULA_EXPORT unsigned int nebula_hash(const char* text) {
    unsigned int h = 2166136261u;
    if (!text) return h;
    while (*text) {
        h ^= (unsigned int)(unsigned char)(*text++);
        h *= 16777619u;
    }
    return h;
}

NEBULA_EXPORT int nebula_core_ping() {
    return 0x4E45; // "NE"
}

}
