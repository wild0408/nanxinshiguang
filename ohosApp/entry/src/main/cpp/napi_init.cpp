#include "libkn_api.h"
#include "napi/native_api.h"
#include "hilog/log.h"
#include <rawfile/raw_file_manager.h>
#include <dlfcn.h>

#ifndef LOG_DOMAIN
#define LOG_DOMAIN 0x0000
#endif

static napi_value MainArkUIViewController(napi_env env, napi_callback_info info) {
    return reinterpret_cast<napi_value>(MainArkUIViewController(env));
}

static napi_env g_bridgeEnv = nullptr;
static napi_ref g_bridgeRef = nullptr;

static napi_value InstallBridge(napi_env env, napi_callback_info info) {
    size_t argc = 1;
    napi_value args[1];
    napi_get_cb_info(env, info, &argc, args, nullptr, nullptr);
    if (argc < 1) {
        return nullptr;
    }
    napi_valuetype type = napi_undefined;
    napi_typeof(env, args[0], &type);
    if (type != napi_object) {
        return nullptr;
    }
    if (g_bridgeRef != nullptr) {
        napi_delete_reference(env, g_bridgeRef);
        g_bridgeRef = nullptr;
    }
    if (napi_create_reference(env, args[0], 1, &g_bridgeRef) != napi_ok) {
        g_bridgeRef = nullptr;
        return nullptr;
    }
    g_bridgeEnv = env;
    return nullptr;
}

static napi_value BridgeGetMethod(const char* name) {
    if (g_bridgeEnv == nullptr || g_bridgeRef == nullptr) {
        return nullptr;
    }
    napi_value object = nullptr;
    if (napi_get_reference_value(g_bridgeEnv, g_bridgeRef, &object) != napi_ok || object == nullptr) {
        return nullptr;
    }
    napi_value function = nullptr;
    if (napi_get_named_property(g_bridgeEnv, object, name, &function) != napi_ok) {
        return nullptr;
    }
    napi_valuetype type = napi_undefined;
    napi_typeof(g_bridgeEnv, function, &type);
    return type == napi_function ? function : nullptr;
}

static void BridgeCall1(const char* method, const char* arg) {
    if (g_bridgeEnv == nullptr) {
        return;
    }
    napi_value fn = BridgeGetMethod(method);
    napi_value object = nullptr;
    if (fn == nullptr || napi_get_reference_value(g_bridgeEnv, g_bridgeRef, &object) != napi_ok) {
        return;
    }
    napi_value argv[1];
    napi_create_string_utf8(g_bridgeEnv, arg == nullptr ? "" : arg, NAPI_AUTO_LENGTH, &argv[0]);
    napi_value result = nullptr;
    napi_call_function(g_bridgeEnv, object, fn, 1, argv, &result);
}

static void BridgeCall2(const char* method, const char* arg1, const char* arg2) {
    if (g_bridgeEnv == nullptr) {
        return;
    }
    napi_value fn = BridgeGetMethod(method);
    napi_value object = nullptr;
    if (fn == nullptr || napi_get_reference_value(g_bridgeEnv, g_bridgeRef, &object) != napi_ok) {
        return;
    }
    napi_value argv[2];
    napi_create_string_utf8(g_bridgeEnv, arg1 == nullptr ? "" : arg1, NAPI_AUTO_LENGTH, &argv[0]);
    napi_create_string_utf8(g_bridgeEnv, arg2 == nullptr ? "" : arg2, NAPI_AUTO_LENGTH, &argv[1]);
    napi_value result = nullptr;
    napi_call_function(g_bridgeEnv, object, fn, 2, argv, &result);
}

extern "C" void nanxin_bridge_open_url(const char* url) {
    BridgeCall1("openUrl", url);
}

extern "C" void nanxin_bridge_copy_text(const char* label, const char* text) {
    BridgeCall2("copyText", label, text);
}

extern "C" void nanxin_bridge_show_toast(const char* message) {
    BridgeCall1("showToast", message);
}

extern "C" void nanxin_bridge_haptic(const char* kind) {
    BridgeCall1("performHaptic", kind);
}

EXTERN_C_START
static napi_value Init(napi_env env, napi_value exports) {
    androidx_compose_ui_arkui_init(env, exports);
    napi_property_descriptor desc[] = {
        {"MainArkUIViewController", nullptr, MainArkUIViewController, nullptr, nullptr, nullptr, napi_default, nullptr},
        {"installBridge", nullptr, InstallBridge, nullptr, nullptr, nullptr, napi_default, nullptr},
    };
    napi_define_properties(env, exports, sizeof(desc) / sizeof(desc[0]), desc);
    return exports;
}
EXTERN_C_END

static napi_module nanxinModule = {
    .nm_version = 1,
    .nm_flags = 0,
    .nm_filename = nullptr,
    .nm_register_func = Init,
    .nm_modname = "entry",
    .nm_priv = ((void*)0),
    .reserved = { 0 },
};

extern "C" __attribute__((constructor)) void RegisterEntryModule(void)
{
    napi_module_register(&nanxinModule);
}
