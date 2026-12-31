package com.haooz.nexioui.motion

/**
 * 是否对形变底层背景启用零拷贝轻量快速路径（跳过离屏录层、3×3 镜像重放与逐帧动态 BlurEffect）。
 *
 * - Android 12+：走硬件 RenderNode 离屏纹理缓存，支持流畅的实时镜像模糊；
 * - Android < 12 / 旧版鸿蒙兼容层：不支持 RenderEffect，必须走轻量快速路径；
 * - Skiko（HarmonyOS NEXT / Desktop / iOS）：`GraphicsLayer` 为 `SkPicture` 指令列表，
 *   3×3 平铺会每帧重放整页指令 9 遍且动态半径模糊开销高，走零拷贝 GPU 缩放 + 压暗可稳住高帧率。
 */
internal expect fun useLightweightMorphBackdrop(): Boolean
