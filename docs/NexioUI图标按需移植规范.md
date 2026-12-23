# NexioUI 图标按需移植规范

## 目的

项目统一使用 NexioUI 的 `NexioIcons` 作为图标入口。后续页面需要新图标时，先从 Miuix 图标体系中检索，确认现有 NexioUI 集合中不存在后，再按需移植。

本规范适用于当前 Android 单模块工程和 `com.github.HaoZai000.NexioUI:nexioui-android` 依赖。

## 图标来源

优先级固定如下。

1. 当前 NexioUI 已提供的 `NexioIcons.Xxx`
2. Miuix `miuix-icons-symbol` 中的 `MiuixIcons.Symbol.Xxx`
3. 项目自有矢量图标
4. 本地位图资源

Miuix 图标仓库为 <https://github.com/compose-miuix-ui/miuix>。

NexioUI 图标仓库为 <https://github.com/HaoZai000/NexioUI>。

移植 Miuix 图标时保留 Apache-2.0 版权头和许可证要求。不得删除原始版权信息，也不得把第三方图标误标为项目自有设计。

## 使用前检索

新增图标前按以下顺序搜索。

1. 在源码中搜索 `NexioIcons.`，确认是否已有同义图标。
2. 在 NexioUI 的 `icon/extended` 和 `icon/basic` 中搜索图标名称。
3. 在 Miuix 的 `miuix-icons-symbol` 中搜索精确名称和语义近似名称。
4. 检查图标在页面中的含义、方向和视觉重量，避免只按名称匹配。
5. 只有确认现有图标不能满足需求时，才新增移植文件。

常用搜索命令如下。

```powershell
Get-ChildItem app\src\main -Recurse -File -Filter '*.kt' |
    Select-String -Pattern 'NexioIcons\.'

Get-ChildItem "$env:USERPROFILE\.gradle\caches" -Recurse -File -ErrorAction SilentlyContinue |
    Where-Object { $_.Name -match 'nexioui|miuix' }
```

## 统一调用规则

页面代码统一调用 NexioUI 图标。

```kotlin
Icon(
    imageVector = NexioIcons.Search,
    contentDescription = null,
)
```

按钮组件统一传入 `NexioIcons.Xxx`。

```kotlin
IconButton(
    icon = NexioIcons.Refresh,
    onClick = onRefresh,
)
```

页面源码中不直接调用 `MiuixIcons.Symbol.Xxx`，也不在多个页面重复创建同一个 `ImageVector`。Miuix 只作为移植来源或转换输入。

图标语义必须通过 `contentDescription`、页面上下文或无障碍标签表达。纯装饰图标使用 `null`，可独立操作的图标必须提供可理解的描述。

## 移植方式

### 方式一 依赖 Miuix 转换

适合快速验证和临时确认图形效果。通过 `toImageVector` 将 Miuix 符号转换成 Compose `ImageVector`。

```kotlin
import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector

internal object ImportedMiuixIcons {
    val Search: ImageVector
        get() = MiuixIcons.Symbol.Search.toImageVector(
            weight = SymbolWeights.Regular,
        )
}
```

这种方式只能用于验证或明确记录的过渡实现。页面稳定后，应转换为 NexioUI 本地扩展图标，避免业务页面绑定 Miuix 图标 API。

### 方式二 生成 NexioUI 扩展图标

正式移植时，在 NexioUI 图标源码的对应目录生成文件。

```text
app/src/main/kotlin/com/haooz/nexioui/icon/extended/Search.kt
```

文件使用以下结构。

```kotlin
// Copyright 2026, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0

package com.haooz.nexioui.icon.extended

import androidx.compose.ui.graphics.vector.ImageVector
import com.haooz.nexioui.icon.NexioIcons

val NexioIcons.Search: ImageVector
    get() = NexioIcons.Regular.Search
```

完整实现需要提供五档字重。

```text
NexioIcons.Light.Search
NexioIcons.Normal.Search
NexioIcons.Regular.Search
NexioIcons.Medium.Search
NexioIcons.Demibold.Search
```

默认入口统一指向 `Regular`。

```kotlin
val NexioIcons.Search: ImageVector
    get() = NexioIcons.Regular.Search
```

生成后的 `ImageVector.Builder` 应保持 24dp 默认尺寸、原始 viewport 比例、原始路径方向和非零填充规则。不得为了压缩代码而手工改写路径数据。

## 命名规则

- 使用 Miuix 图标的 PascalCase 名称。
- 名称冲突时保留 NexioUI 已有名称，并在移植记录中注明来源名称。
- 方向必须写入名称，例如 `ChevronBackward` 和 `ChevronForward`。
- 填充形态必须写入名称，例如 `Favorites` 和 `FavoritesFill`。
- 不使用 `Icon1`、`Icon2`、`NewIcon` 等无语义名称。
- 不根据页面名称命名通用图标，例如不要使用 `ServiceRefresh`。

## 选择字重

- 默认使用 `Regular`。
- 小尺寸、低对比度界面优先使用 `Medium`。
- 强调操作或深色背景下需要更高视觉重量时使用 `Demibold`。
- `Light` 和 `Normal` 只在视觉稿或现有页面明确要求时使用。
- 同一组导航图标和同一层级操作图标应保持相同字重。

## 按需移植边界

每次只移植当前功能需要的图标，不批量复制 Miuix 的完整 581 个符号集合。

新增移植前应满足以下条件。

- 已找到明确的页面使用位置。
- 已确认 NexioUI 现有图标无法表达该语义。
- 已确认 Miuix 图标名称和视觉含义。
- 已确定默认字重和无障碍描述。
- 已保留版权和许可证信息。

未被页面或组件调用的移植图标不应提交。删除功能时同步检查对应图标是否还被使用。

## 验证清单

提交前完成以下检查。

- `NexioIcons.Xxx` 能被 Kotlin 编译器解析。
- 五档字重的属性名称一致。
- 默认入口指向 `Regular`。
- 图标在浅色和深色主题下都能正确着色。
- 24dp、32dp 和按钮内尺寸下没有裁切或偏移。
- RTL 场景下方向图标符合语义。
- 可操作图标具有 `contentDescription` 或等效无障碍标签。
- 许可证和版权头已保留。
- 项目代码没有新增对 `MiuixIcons.Symbol` 的直接调用。
- `:app:assembleDebug` 和相关单元测试通过。

## 当前项目基准

当前项目依赖 NexioUI 的版本为 `3fa6c2fb7e`，图标包为 `com.haooz.nexioui.icon.extended.*`。现有目录和已调用图标记录见 [NexioUI可调用图标目录](file:///D:/Vaults/ai/1-%E9%A1%B9%E7%9B%AE/nanxinshiguang/%E5%AD%A6%E4%B9%A0%E7%AC%94%E8%AE%B0/NexioUI%E5%8F%AF%E8%B0%83%E7%94%A8%E5%9B%BE%E6%A0%87%E7%9B%AE%E5%BD%95.md)。
