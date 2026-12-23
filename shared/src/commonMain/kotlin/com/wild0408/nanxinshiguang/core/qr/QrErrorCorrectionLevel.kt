package com.wild0408.nanxinshiguang.core.qr

/**
 * QR Code 纠错等级（ISO/IEC 18004）。
 *
 * [formatBits] 是写入格式信息（Format Information）的 2 位编码，注意其取值顺序与枚举声明顺序不同：
 * L=01、M=00、Q=11、H=10。
 */
enum class QrErrorCorrectionLevel(internal val formatBits: Int) {
    L(0b01),
    M(0b00),
    Q(0b11),
    H(0b10),
}
