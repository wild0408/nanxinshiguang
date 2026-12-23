package com.wild0408.nanxinshiguang.core.qr

/**
 * 编码完成的 QR Code Model 2 模块矩阵（不包含 quiet zone）。
 *
 * 坐标系：`x` 为列（从左到右 0..size-1），`y` 为行（从上到下 0..size-1）；
 * `true` 表示黑色（深色）模块，`false` 表示白色（浅色）模块。
 * 矩阵大小为 `17 + 4 * version`。
 */
class QrCodeMatrix internal constructor(
    val version: Int,
    val errorCorrectionLevel: QrErrorCorrectionLevel,
    val maskPattern: Int,
    private val modules: BooleanArray,
) {
    val size: Int = version * 4 + 17

    init {
        require(version in 1..40) { "QR version 必须在 1..40 之间：$version" }
        require(maskPattern in 0..7) { "QR mask 必须在 0..7 之间：$maskPattern" }
        require(modules.size == size * size) {
            "模块数量与版本不匹配：version=$version, size=$size, modules=${modules.size}"
        }
    }

    /** 返回 (x, y) 处是否为黑色模块；越界返回 false，便于调用方安全查询。 */
    fun isDark(x: Int, y: Int): Boolean {
        if (x !in 0 until size || y !in 0 until size) return false
        return modules[y * size + x]
    }

    /** 运算符重载：`matrix[x, y]` 等价于 `matrix.isDark(x, y)`。 */
    operator fun get(x: Int, y: Int): Boolean = isDark(x, y)

    /** 返回模块数组的拷贝（行优先，`index = y * size + x`）。 */
    fun copyModules(): BooleanArray = modules.copyOf()

    /** 调试/测试用：以 `#`（黑）与 `.`（白）输出每一行。 */
    fun toAsciiRows(): List<String> = List(size) { y ->
        buildString(size) {
            for (x in 0 until size) append(if (modules[y * size + x]) '#' else '.')
        }
    }
}
