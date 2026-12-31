package com.haooz.nexioui.motion

import com.haooz.softglass.platform.isRenderEffectSupported

internal actual fun useLightweightMorphBackdrop(): Boolean = !isRenderEffectSupported()
