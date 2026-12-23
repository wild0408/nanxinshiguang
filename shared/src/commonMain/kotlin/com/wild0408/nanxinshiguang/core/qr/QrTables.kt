package com.wild0408.nanxinshiguang.core.qr

/**
 * 一个版本 + 纠错等级对应的 Reed-Solomon 分块结构。
 *
 * QR 规范将数据码字分成若干块：Group 1 每块 [group1DataCodewords] 个数据码字、
 * Group 2（可能为 0 块）每块 [group2DataCodewords] 个数据码字；每块附加
 * [ecCodewordsPerBlock] 个纠错码字。
 */
internal class QrEcBlockInfo(
    val ecCodewordsPerBlock: Int,
    val group1BlockCount: Int,
    val group1DataCodewords: Int,
    val group2BlockCount: Int,
    val group2DataCodewords: Int,
) {
    val totalBlocks: Int get() = group1BlockCount + group2BlockCount
    val totalDataCodewords: Int
        get() = group1BlockCount * group1DataCodewords + group2BlockCount * group2DataCodewords
    val totalCodewords: Int get() = totalDataCodewords + totalBlocks * ecCodewordsPerBlock
}

/**
 * QR Code Model 2 版本 1–40 的静态参数表（与 ISO/IEC 18004 及 ZXing `Version` 表一致）。
 */
internal object QrTables {
    fun ecBlocks(version: Int, level: QrErrorCorrectionLevel): QrEcBlockInfo {
        require(version in 1..40) { "QR version 必须在 1..40 之间：$version" }
        return QR_EC_BLOCKS[version - 1][level.ordinal]
    }

    fun alignmentPatternCenters(version: Int): IntArray {
        require(version in 1..40) { "QR version 必须在 1..40 之间：$version" }
        return QR_ALIGNMENT_PATTERN_POSITIONS[version - 1]
    }

    // 版本 1..40，每项依次为 L / M / Q / H 的纠错分块结构。
    internal val QR_EC_BLOCKS: Array<Array<QrEcBlockInfo>> = arrayOf(
        // version 1
        arrayOf(
            QrEcBlockInfo(7, 1, 19, 0, 0), // L total=26
            QrEcBlockInfo(10, 1, 16, 0, 0), // M total=26
            QrEcBlockInfo(13, 1, 13, 0, 0), // Q total=26
            QrEcBlockInfo(17, 1, 9, 0, 0), // H total=26
        ),
        // version 2
        arrayOf(
            QrEcBlockInfo(10, 1, 34, 0, 0), // L total=44
            QrEcBlockInfo(16, 1, 28, 0, 0), // M total=44
            QrEcBlockInfo(22, 1, 22, 0, 0), // Q total=44
            QrEcBlockInfo(28, 1, 16, 0, 0), // H total=44
        ),
        // version 3
        arrayOf(
            QrEcBlockInfo(15, 1, 55, 0, 0), // L total=70
            QrEcBlockInfo(26, 1, 44, 0, 0), // M total=70
            QrEcBlockInfo(18, 2, 17, 0, 0), // Q total=70
            QrEcBlockInfo(22, 2, 13, 0, 0), // H total=70
        ),
        // version 4
        arrayOf(
            QrEcBlockInfo(20, 1, 80, 0, 0), // L total=100
            QrEcBlockInfo(18, 2, 32, 0, 0), // M total=100
            QrEcBlockInfo(26, 2, 24, 0, 0), // Q total=100
            QrEcBlockInfo(16, 4, 9, 0, 0), // H total=100
        ),
        // version 5
        arrayOf(
            QrEcBlockInfo(26, 1, 108, 0, 0), // L total=134
            QrEcBlockInfo(24, 2, 43, 0, 0), // M total=134
            QrEcBlockInfo(18, 2, 15, 2, 16), // Q total=134
            QrEcBlockInfo(22, 2, 11, 2, 12), // H total=134
        ),
        // version 6
        arrayOf(
            QrEcBlockInfo(18, 2, 68, 0, 0), // L total=172
            QrEcBlockInfo(16, 4, 27, 0, 0), // M total=172
            QrEcBlockInfo(24, 4, 19, 0, 0), // Q total=172
            QrEcBlockInfo(28, 4, 15, 0, 0), // H total=172
        ),
        // version 7
        arrayOf(
            QrEcBlockInfo(20, 2, 78, 0, 0), // L total=196
            QrEcBlockInfo(18, 4, 31, 0, 0), // M total=196
            QrEcBlockInfo(18, 2, 14, 4, 15), // Q total=196
            QrEcBlockInfo(26, 4, 13, 1, 14), // H total=196
        ),
        // version 8
        arrayOf(
            QrEcBlockInfo(24, 2, 97, 0, 0), // L total=242
            QrEcBlockInfo(22, 2, 38, 2, 39), // M total=242
            QrEcBlockInfo(22, 4, 18, 2, 19), // Q total=242
            QrEcBlockInfo(26, 4, 14, 2, 15), // H total=242
        ),
        // version 9
        arrayOf(
            QrEcBlockInfo(30, 2, 116, 0, 0), // L total=292
            QrEcBlockInfo(22, 3, 36, 2, 37), // M total=292
            QrEcBlockInfo(20, 4, 16, 4, 17), // Q total=292
            QrEcBlockInfo(24, 4, 12, 4, 13), // H total=292
        ),
        // version 10
        arrayOf(
            QrEcBlockInfo(18, 2, 68, 2, 69), // L total=346
            QrEcBlockInfo(26, 4, 43, 1, 44), // M total=346
            QrEcBlockInfo(24, 6, 19, 2, 20), // Q total=346
            QrEcBlockInfo(28, 6, 15, 2, 16), // H total=346
        ),
        // version 11
        arrayOf(
            QrEcBlockInfo(20, 4, 81, 0, 0), // L total=404
            QrEcBlockInfo(30, 1, 50, 4, 51), // M total=404
            QrEcBlockInfo(28, 4, 22, 4, 23), // Q total=404
            QrEcBlockInfo(24, 3, 12, 8, 13), // H total=404
        ),
        // version 12
        arrayOf(
            QrEcBlockInfo(24, 2, 92, 2, 93), // L total=466
            QrEcBlockInfo(22, 6, 36, 2, 37), // M total=466
            QrEcBlockInfo(26, 4, 20, 6, 21), // Q total=466
            QrEcBlockInfo(28, 7, 14, 4, 15), // H total=466
        ),
        // version 13
        arrayOf(
            QrEcBlockInfo(26, 4, 107, 0, 0), // L total=532
            QrEcBlockInfo(22, 8, 37, 1, 38), // M total=532
            QrEcBlockInfo(24, 8, 20, 4, 21), // Q total=532
            QrEcBlockInfo(22, 12, 11, 4, 12), // H total=532
        ),
        // version 14
        arrayOf(
            QrEcBlockInfo(30, 3, 115, 1, 116), // L total=581
            QrEcBlockInfo(24, 4, 40, 5, 41), // M total=581
            QrEcBlockInfo(20, 11, 16, 5, 17), // Q total=581
            QrEcBlockInfo(24, 11, 12, 5, 13), // H total=581
        ),
        // version 15
        arrayOf(
            QrEcBlockInfo(22, 5, 87, 1, 88), // L total=655
            QrEcBlockInfo(24, 5, 41, 5, 42), // M total=655
            QrEcBlockInfo(30, 5, 24, 7, 25), // Q total=655
            QrEcBlockInfo(24, 11, 12, 7, 13), // H total=655
        ),
        // version 16
        arrayOf(
            QrEcBlockInfo(24, 5, 98, 1, 99), // L total=733
            QrEcBlockInfo(28, 7, 45, 3, 46), // M total=733
            QrEcBlockInfo(24, 15, 19, 2, 20), // Q total=733
            QrEcBlockInfo(30, 3, 15, 13, 16), // H total=733
        ),
        // version 17
        arrayOf(
            QrEcBlockInfo(28, 1, 107, 5, 108), // L total=815
            QrEcBlockInfo(28, 10, 46, 1, 47), // M total=815
            QrEcBlockInfo(28, 1, 22, 15, 23), // Q total=815
            QrEcBlockInfo(28, 2, 14, 17, 15), // H total=815
        ),
        // version 18
        arrayOf(
            QrEcBlockInfo(30, 5, 120, 1, 121), // L total=901
            QrEcBlockInfo(26, 9, 43, 4, 44), // M total=901
            QrEcBlockInfo(28, 17, 22, 1, 23), // Q total=901
            QrEcBlockInfo(28, 2, 14, 19, 15), // H total=901
        ),
        // version 19
        arrayOf(
            QrEcBlockInfo(28, 3, 113, 4, 114), // L total=991
            QrEcBlockInfo(26, 3, 44, 11, 45), // M total=991
            QrEcBlockInfo(26, 17, 21, 4, 22), // Q total=991
            QrEcBlockInfo(26, 9, 13, 16, 14), // H total=991
        ),
        // version 20
        arrayOf(
            QrEcBlockInfo(28, 3, 107, 5, 108), // L total=1085
            QrEcBlockInfo(26, 3, 41, 13, 42), // M total=1085
            QrEcBlockInfo(30, 15, 24, 5, 25), // Q total=1085
            QrEcBlockInfo(28, 15, 15, 10, 16), // H total=1085
        ),
        // version 21
        arrayOf(
            QrEcBlockInfo(28, 4, 116, 4, 117), // L total=1156
            QrEcBlockInfo(26, 17, 42, 0, 0), // M total=1156
            QrEcBlockInfo(28, 17, 22, 6, 23), // Q total=1156
            QrEcBlockInfo(30, 19, 16, 6, 17), // H total=1156
        ),
        // version 22
        arrayOf(
            QrEcBlockInfo(28, 2, 111, 7, 112), // L total=1258
            QrEcBlockInfo(28, 17, 46, 0, 0), // M total=1258
            QrEcBlockInfo(30, 7, 24, 16, 25), // Q total=1258
            QrEcBlockInfo(24, 34, 13, 0, 0), // H total=1258
        ),
        // version 23
        arrayOf(
            QrEcBlockInfo(30, 4, 121, 5, 122), // L total=1364
            QrEcBlockInfo(28, 4, 47, 14, 48), // M total=1364
            QrEcBlockInfo(30, 11, 24, 14, 25), // Q total=1364
            QrEcBlockInfo(30, 16, 15, 14, 16), // H total=1364
        ),
        // version 24
        arrayOf(
            QrEcBlockInfo(30, 6, 117, 4, 118), // L total=1474
            QrEcBlockInfo(28, 6, 45, 14, 46), // M total=1474
            QrEcBlockInfo(30, 11, 24, 16, 25), // Q total=1474
            QrEcBlockInfo(30, 30, 16, 2, 17), // H total=1474
        ),
        // version 25
        arrayOf(
            QrEcBlockInfo(26, 8, 106, 4, 107), // L total=1588
            QrEcBlockInfo(28, 8, 47, 13, 48), // M total=1588
            QrEcBlockInfo(30, 7, 24, 22, 25), // Q total=1588
            QrEcBlockInfo(30, 22, 15, 13, 16), // H total=1588
        ),
        // version 26
        arrayOf(
            QrEcBlockInfo(28, 10, 114, 2, 115), // L total=1706
            QrEcBlockInfo(28, 19, 46, 4, 47), // M total=1706
            QrEcBlockInfo(28, 28, 22, 6, 23), // Q total=1706
            QrEcBlockInfo(30, 33, 16, 4, 17), // H total=1706
        ),
        // version 27
        arrayOf(
            QrEcBlockInfo(30, 8, 122, 4, 123), // L total=1828
            QrEcBlockInfo(28, 22, 45, 3, 46), // M total=1828
            QrEcBlockInfo(30, 8, 23, 26, 24), // Q total=1828
            QrEcBlockInfo(30, 12, 15, 28, 16), // H total=1828
        ),
        // version 28
        arrayOf(
            QrEcBlockInfo(30, 3, 117, 10, 118), // L total=1921
            QrEcBlockInfo(28, 3, 45, 23, 46), // M total=1921
            QrEcBlockInfo(30, 4, 24, 31, 25), // Q total=1921
            QrEcBlockInfo(30, 11, 15, 31, 16), // H total=1921
        ),
        // version 29
        arrayOf(
            QrEcBlockInfo(30, 7, 116, 7, 117), // L total=2051
            QrEcBlockInfo(28, 21, 45, 7, 46), // M total=2051
            QrEcBlockInfo(30, 1, 23, 37, 24), // Q total=2051
            QrEcBlockInfo(30, 19, 15, 26, 16), // H total=2051
        ),
        // version 30
        arrayOf(
            QrEcBlockInfo(30, 5, 115, 10, 116), // L total=2185
            QrEcBlockInfo(28, 19, 47, 10, 48), // M total=2185
            QrEcBlockInfo(30, 15, 24, 25, 25), // Q total=2185
            QrEcBlockInfo(30, 23, 15, 25, 16), // H total=2185
        ),
        // version 31
        arrayOf(
            QrEcBlockInfo(30, 13, 115, 3, 116), // L total=2323
            QrEcBlockInfo(28, 2, 46, 29, 47), // M total=2323
            QrEcBlockInfo(30, 42, 24, 1, 25), // Q total=2323
            QrEcBlockInfo(30, 23, 15, 28, 16), // H total=2323
        ),
        // version 32
        arrayOf(
            QrEcBlockInfo(30, 17, 115, 0, 0), // L total=2465
            QrEcBlockInfo(28, 10, 46, 23, 47), // M total=2465
            QrEcBlockInfo(30, 10, 24, 35, 25), // Q total=2465
            QrEcBlockInfo(30, 19, 15, 35, 16), // H total=2465
        ),
        // version 33
        arrayOf(
            QrEcBlockInfo(30, 17, 115, 1, 116), // L total=2611
            QrEcBlockInfo(28, 14, 46, 21, 47), // M total=2611
            QrEcBlockInfo(30, 29, 24, 19, 25), // Q total=2611
            QrEcBlockInfo(30, 11, 15, 46, 16), // H total=2611
        ),
        // version 34
        arrayOf(
            QrEcBlockInfo(30, 13, 115, 6, 116), // L total=2761
            QrEcBlockInfo(28, 14, 46, 23, 47), // M total=2761
            QrEcBlockInfo(30, 44, 24, 7, 25), // Q total=2761
            QrEcBlockInfo(30, 59, 16, 1, 17), // H total=2761
        ),
        // version 35
        arrayOf(
            QrEcBlockInfo(30, 12, 121, 7, 122), // L total=2876
            QrEcBlockInfo(28, 12, 47, 26, 48), // M total=2876
            QrEcBlockInfo(30, 39, 24, 14, 25), // Q total=2876
            QrEcBlockInfo(30, 22, 15, 41, 16), // H total=2876
        ),
        // version 36
        arrayOf(
            QrEcBlockInfo(30, 6, 121, 14, 122), // L total=3034
            QrEcBlockInfo(28, 6, 47, 34, 48), // M total=3034
            QrEcBlockInfo(30, 46, 24, 10, 25), // Q total=3034
            QrEcBlockInfo(30, 2, 15, 64, 16), // H total=3034
        ),
        // version 37
        arrayOf(
            QrEcBlockInfo(30, 17, 122, 4, 123), // L total=3196
            QrEcBlockInfo(28, 29, 46, 14, 47), // M total=3196
            QrEcBlockInfo(30, 49, 24, 10, 25), // Q total=3196
            QrEcBlockInfo(30, 24, 15, 46, 16), // H total=3196
        ),
        // version 38
        arrayOf(
            QrEcBlockInfo(30, 4, 122, 18, 123), // L total=3362
            QrEcBlockInfo(28, 13, 46, 32, 47), // M total=3362
            QrEcBlockInfo(30, 48, 24, 14, 25), // Q total=3362
            QrEcBlockInfo(30, 42, 15, 32, 16), // H total=3362
        ),
        // version 39
        arrayOf(
            QrEcBlockInfo(30, 20, 117, 4, 118), // L total=3532
            QrEcBlockInfo(28, 40, 47, 7, 48), // M total=3532
            QrEcBlockInfo(30, 43, 24, 22, 25), // Q total=3532
            QrEcBlockInfo(30, 10, 15, 67, 16), // H total=3532
        ),
        // version 40
        arrayOf(
            QrEcBlockInfo(30, 19, 118, 6, 119), // L total=3706
            QrEcBlockInfo(28, 18, 47, 31, 48), // M total=3706
            QrEcBlockInfo(30, 34, 24, 34, 25), // Q total=3706
            QrEcBlockInfo(30, 20, 15, 61, 16), // H total=3706
        ),
    )
    // 版本 1..40 的对齐图案中心坐标。
    internal val QR_ALIGNMENT_PATTERN_POSITIONS: Array<IntArray> = arrayOf(
        intArrayOf(), // v1
        intArrayOf(6, 18), // v2
        intArrayOf(6, 22), // v3
        intArrayOf(6, 26), // v4
        intArrayOf(6, 30), // v5
        intArrayOf(6, 34), // v6
        intArrayOf(6, 22, 38), // v7
        intArrayOf(6, 24, 42), // v8
        intArrayOf(6, 26, 46), // v9
        intArrayOf(6, 28, 50), // v10
        intArrayOf(6, 30, 54), // v11
        intArrayOf(6, 32, 58), // v12
        intArrayOf(6, 34, 62), // v13
        intArrayOf(6, 26, 46, 66), // v14
        intArrayOf(6, 26, 48, 70), // v15
        intArrayOf(6, 26, 50, 74), // v16
        intArrayOf(6, 30, 54, 78), // v17
        intArrayOf(6, 30, 56, 82), // v18
        intArrayOf(6, 30, 58, 86), // v19
        intArrayOf(6, 34, 62, 90), // v20
        intArrayOf(6, 28, 50, 72, 94), // v21
        intArrayOf(6, 26, 50, 74, 98), // v22
        intArrayOf(6, 30, 54, 78, 102), // v23
        intArrayOf(6, 28, 54, 80, 106), // v24
        intArrayOf(6, 32, 58, 84, 110), // v25
        intArrayOf(6, 30, 58, 86, 114), // v26
        intArrayOf(6, 34, 62, 90, 118), // v27
        intArrayOf(6, 26, 50, 74, 98, 122), // v28
        intArrayOf(6, 30, 54, 78, 102, 126), // v29
        intArrayOf(6, 26, 52, 78, 104, 130), // v30
        intArrayOf(6, 30, 56, 82, 108, 134), // v31
        intArrayOf(6, 34, 60, 86, 112, 138), // v32
        intArrayOf(6, 30, 58, 86, 114, 142), // v33
        intArrayOf(6, 34, 62, 90, 118, 146), // v34
        intArrayOf(6, 30, 54, 78, 102, 126, 150), // v35
        intArrayOf(6, 24, 50, 76, 102, 128, 154), // v36
        intArrayOf(6, 28, 54, 80, 106, 132, 158), // v37
        intArrayOf(6, 32, 58, 84, 110, 136, 162), // v38
        intArrayOf(6, 26, 54, 82, 110, 138, 166), // v39
        intArrayOf(6, 30, 58, 86, 114, 142, 170), // v40
    )
}
