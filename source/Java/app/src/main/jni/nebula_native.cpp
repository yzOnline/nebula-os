#include <jni.h>
#include <cmath>
#include <cstring>
#include <string>
#include <android/log.h>

#define LOG_TAG "NebulaNative"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

static const char *kEngine = "NebulaCore Native 1.0";

extern "C" JNIEXPORT jstring JNICALL
Java_com_nebula_nebulaos_MainActivity_nativeInfo(JNIEnv *env, jclass) {
    std::string s = std::string(kEngine) + "  ·  ";
#if defined(__aarch64__)
    s += "arm64-v8a";
#elif defined(__ARM_ARCH_7A__)
    s += "armeabi-v7a";
#else
    s += "unknown-abi";
#endif
    s += "  ·  JNI 已连接";
    return env->NewStringUTF(s.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_nebula_nebulaos_MainActivity_nativeAbi(JNIEnv *env, jclass) {
#if defined(__aarch64__)
    return env->NewStringUTF("arm64-v8a");
#elif defined(__ARM_ARCH_7A__)
    return env->NewStringUTF("armeabi-v7a");
#else
    return env->NewStringUTF("unknown");
#endif
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_nebula_nebulaos_MainActivity_nativeBench(JNIEnv *, jclass, jint n) {
    if (n <= 0) n = 100000;
    double acc = 0.0;
    for (int i = 1; i <= n; ++i) {
        acc += std::sqrt((double) i) * 0.5 + std::sin((double) i) * 0.25;
    }
    long long v = (long long) (acc * 1000.0);
    return (jlong) (v % 1000000007LL);
}

extern "C" JNIEXPORT jlong JNICALL
Java_com_nebula_nebulaos_MainActivity_nativeTick(JNIEnv *, jclass, jlong lastNanos) {
    return lastNanos;
}
