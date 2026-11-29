#include <jni.h>
namespace node {
int Start(int argc, char* argv[]);
}

#include <cstdlib>
#include <unistd.h>

extern "C" JNIEXPORT jint JNICALL
Java_io_warvex_mobile_NativeNode_startNode(
    JNIEnv* env,
    jclass,
    jstring root_path,
    jstring cache_path
) {
    const char* root = env->GetStringUTFChars(root_path, nullptr);
    const char* cache = env->GetStringUTFChars(cache_path, nullptr);

    // Android apps have no /tmp and an unreliable HOME by default. Set both
    // before Node creates its Environment or loads any npm dependency.
    setenv("TMPDIR", cache, 1);
    setenv("HOME", root, 1);
    setenv("UV_THREADPOOL_SIZE", "2", 1);
    setenv("WARVEX_LAN_MODE", "1", 1);
    chdir(root);

    char arg0[] = "node";
    char arg1[] = "src/server/Server.mjs";
    char* argv[] = {arg0, arg1, nullptr};
    const int result = node::Start(2, argv);

    env->ReleaseStringUTFChars(cache_path, cache);
    env->ReleaseStringUTFChars(root_path, root);
    return static_cast<jint>(result);
}
