package com.wild0408.nanxinshiguang.feature.express.data

/**
 * 本地快递取件短信解析器（纯 Kotlin，无 Android 运行时依赖，便于单元测试）。
 *
 * 支持常见校园驿站、快递柜及各大快递公司短信格式，包括：
 * - 菜鸟驿站、妈妈驿站、驿小哥、兔喜生活、丰巢、近邻宝、速递易、小兵驿站、熊猫快收、多多驿站等；
 * - 顺丰、京东、圆通、中通、韵达、申通、极兔、中国邮政、德邦等；
 * - 单条短信包含多个取件码（如 `1-2-3045、1-2-3046`）；
 * - 批量粘贴多条短信文本。
 */
object ExpressSmsParser {

    private data class BrandRule(
        val canonical: String,
        val keywords: List<String>,
    )

    private val courierBrandRules = listOf(
        BrandRule("顺丰速运", listOf("顺丰速运", "顺丰快递", "顺丰同城", "顺丰")),
        BrandRule("京东快递", listOf("京东快递", "京东物流", "京东包裹", "京东")),
        BrandRule("圆通快递", listOf("圆通速递", "圆通快递", "圆通")),
        BrandRule("中通快递", listOf("中通快递", "中通速递", "中通")),
        BrandRule("韵达快递", listOf("韵达快递", "韵达速递", "韵达")),
        BrandRule("申通快递", listOf("申通快递", "申通速递", "申通")),
        BrandRule("极兔速递", listOf("极兔速递", "极兔快递", "极兔")),
        BrandRule("中国邮政", listOf("中国邮政", "邮政快递", "邮政速递", "EMS", "邮政")),
        BrandRule("德邦快递", listOf("德邦快递", "德邦物流", "德邦")),
        BrandRule("菜鸟速递", listOf("菜鸟速递", "丹鸟")),
        BrandRule("百世快递", listOf("百世快递", "百世")),
        BrandRule("天天快递", listOf("天天快递")),
        BrandRule("跨越速运", listOf("跨越速运")),
        BrandRule("安能物流", listOf("安能物流")),
    )

    private val platformRules = listOf(
        BrandRule("菜鸟驿站", listOf("菜鸟驿站", "菜鸟裹裹", "菜鸟")),
        BrandRule("妈妈驿站", listOf("妈妈驿站")),
        BrandRule("驿小哥", listOf("驿小哥")),
        BrandRule("丰巢", listOf("丰巢科技", "丰巢智能柜", "丰巢柜", "丰巢")),
        BrandRule("兔喜生活", listOf("兔喜生活", "兔喜快递超市", "兔喜超市", "兔喜")),
        BrandRule("近邻宝", listOf("近邻宝")),
        BrandRule("速递易", listOf("中邮速递易", "速递易")),
        BrandRule("小兵驿站", listOf("小兵驿站")),
        BrandRule("熊猫快收", listOf("熊猫快收")),
        BrandRule("多多驿站", listOf("多多驿站")),
        BrandRule("京东派", listOf("京东派")),
        BrandRule("蓝店", listOf("蓝店")),
    )

    private val explicitCodeCueRegex = Regex(
        """(?:取件码|取货码|提货码|开箱码|提取码|领取码|取件编号|货架号)""",
    )

    private val expressContextCueRegex = Regex(
        """(?:取件码|取货码|提货码|开箱码|提取码|领取码|驿站|快递柜|自提柜|丰巢|菜鸟|妈妈驿站|驿小哥|兔喜|近邻宝|速递易|小兵|熊猫快收|多多驿站|京东派|快递超市|快递站|代收点|收发室|号柜|快递|包裹|快件|取件|取货|提货|开箱|自提)""",
    )

    private val otpRejectRegex = Regex(
        """(?:验证码|校验码|动态码|动态密码|登录码|登录密码|确认码|授权码|短信码|切勿泄露|不要告诉他人|打死也不要告诉|非本人操作)""",
    )

    private val completedPickupRejectRegex = Regex(
        """(?:已签收|已完成取件|已成功取件|已由本人签收|已代签收|已被取走|取件成功)""",
    )

    private val signatureRegex = Regex("""【([^】]{1,24})】|\[([^\]]{1,24})\]""")
    private val urlRegex = Regex("""https?://\S+""", RegexOption.IGNORE_CASE)
    private val dateLikeRegex = Regex("""^(?:19|20)\d{2}-\d{1,2}(?:-\d{1,2})?$""")
    private val landlineLikeRegex = Regex("""^(?:0\d{2,3}-\d{7,8}|[48]00-\d{3}-\d{4})$""")
    private val mobilePhoneLikeRegex = Regex("""^1[3-9]\d{9}$""")
    private val timeRangeLikeRegex = Regex("""^\d{1,2}:\d{2}-\d{1,2}:\d{2}$""")

    private const val CODE_TOKEN_PATTERN =
        """[A-Za-z0-9]{1,5}(?:-[A-Za-z0-9]{1,6}){1,3}|[A-Za-z]{0,2}\d{4,8}[A-Za-z]?"""

    private val explicitLabelCodeRegex = Regex(
        """(?:取件码|取货码|提货码|开箱码|提取码|领取码|取件编号|货架号)(?:(?:为|是|：|:|\s|凭取件码|凭取货码|凭提货码|凭开箱码|凭提取码|凭|码)+)?[\[【(（"“]?($CODE_TOKEN_PATTERN)((?:[、,，/和及]\s*(?:$CODE_TOKEN_PATTERN))*)""",
    )

    private val verbAnchoredCodeRegex = Regex(
        """(?:请?可?凭|凭码|请持|持码)(?:取件码|取货码|提货码|开箱码|提取码|码|：|:|\s|[\[【(（"“])*($CODE_TOKEN_PATTERN)((?:[、,，/和及]\s*(?:$CODE_TOKEN_PATTERN))*)""",
    )

    private val standaloneHyphenCodeRegex = Regex(
        """(?<![0-9A-Za-z\-:])([A-Za-z0-9]{1,4}-[A-Za-z0-9]{1,4}-[A-Za-z0-9]{2,6}|[A-Za-z]\d{0,2}-\d{3,6})(?![0-9A-Za-z\-:])""",
    )

    private val codeTokenSplitRegex = Regex("""[、,，/和及\s]+""")

    private val arrivalStationRegex = Regex(
        """(?:已到达|已到|已放至|已存放至|已存入|已投放至|已投递至|已送达至|已送达|已代收至|已暂存至|存放在|存放于|暂存于|到达|放至|存入|投放至|投递至|送达至|送至)\s*[：:]?\s*([^，,。！!；;？?\n\r]{2,48})""",
    )

    private val labeledStationRegex = Regex(
        """(?:取件地址|取货地址|驿站地址|自提地址|驿站名称|取件地点|自提点|地址|地点|网点)\s*[：:]\s*([^，,。！!；;？?\n\r]{2,48})""",
    )

    private val directionalStationRegex = Regex(
        """(?:请到|请至|到店|前往|至|到)\s*([^，,。！!；;？?\n\r]{2,48})""",
    )

    private val nounPhraseStationRegex = Regex(
        """([\u4e00-\u9fa5A-Za-z0-9()（）\-]{2,32}(?:驿站|快递柜|自提柜|丰巢柜|速递易柜|近邻宝柜|快递超市|快递站|代收点|收发室|京东派|兔喜超市|号柜)(?:\d+号柜|[A-Za-z0-9]+号?柜)?)""",
    )

    private val stationStopTailRegex = Regex(
        """(?:取件|取货|提取|领取|自提|开箱|取出|扫码|刷脸|可凭|请凭|凭|取走|拿取|营业时间|详询|联系|咨询|有疑问|超时|滞留|免费保管|请及时|请尽快|请于|并于|点击|查看|关注).*$""",
    )

    private val locationKeywordRegex = Regex(
        """(?:驿站|柜|站|超市|店|楼|苑|区|点|室|中心|处|门|大学|南信大|学院|丰巢|菜鸟|兔喜|近邻宝|速递易|京东派|妈妈|盘城|气象谷|文德|沁园|尚贤|明德|滨江|路|号|街|巷|村|镇|园)""",
    )

    private val invalidStationExact = setOf(
        "店", "点", "处", "柜", "站", "取件", "取货", "提取", "领取", "自提",
        "您", "您的", "本人", "这里", "此", "该处", "手机", "短信", "微信", "支付宝",
    )

    private val trackingTailRegexes = listOf(
        Regex("""(?:尾号|单号尾号|运单尾号|包裹尾号)\s*([0-9A-Za-z]{4,6})"""),
        Regex("""(?:顺丰|京东|圆通|中通|韵达|申通|极兔|邮政|德邦|百世|天天)(?:快递|速递|速运|物流)?\s*(\d{4})(?!\d)"""),
    )

    private val mapPrefixStripRegex = Regex(
        """^(?:江苏省)?(?:南京市)?(?:江北新区|浦口区)?(?:盘城街道|盘城镇)?(?:南京信息工程大学|南信大)?""",
    )

    private val mapSuffixStripRegex = Regex(
        """(?:\d+号柜|[A-Za-z0-9]+号?柜|菜鸟驿站|妈妈驿站|兔喜快递超市|兔喜超市|兔喜生活|丰巢智能柜|丰巢柜|近邻宝快递柜|近邻宝柜|速递易柜|快递柜|自提柜|快递超市|快递站|代收点|驿站|收发室|店)+$""",
    )

    /**
     * 解析单条短信；若短信内包含多个取件码，会按顺序拆分为多条 [ParsedExpressSms]。
     */
    fun parse(rawSms: String): List<ParsedExpressSms> {
        val original = rawSms.trim()
        if (original.isEmpty()) return emptyList()

        val normalized = normalizeText(original)
        val hasExplicitCodeCue = explicitCodeCueRegex.containsMatchIn(normalized)
        val hasExpressCue = hasExplicitCodeCue || expressContextCueRegex.containsMatchIn(normalized)
        if (!hasExpressCue) return emptyList()

        // 严格过滤验证码类短信（除非明确含“取件码/取货码/提货码/开箱码”等字样）
        if (otpRejectRegex.containsMatchIn(normalized) && !hasExplicitCodeCue) {
            return emptyList()
        }

        // 过滤已签收/已取走通知（除非同时附带取件码）
        if (completedPickupRejectRegex.containsMatchIn(normalized) && !hasExplicitCodeCue) {
            return emptyList()
        }

        val codes = extractPickupCodes(normalized, hasExplicitCodeCue)
        if (codes.isEmpty()) return emptyList()

        val signatures = extractSignatures(normalized)
        val bodyWithoutSignatures = signatureRegex.replace(normalized, " ")
            .replace(urlRegex, " ")
            .trim()

        val (carrier, platform) = extractCarrierAndPlatform(
            signatures = signatures,
            body = bodyWithoutSignatures,
            fullText = normalized,
        )
        val station = extractStation(
            body = bodyWithoutSignatures,
            platform = platform,
            carrier = carrier,
        )
        val trackingTail = extractTrackingTail(bodyWithoutSignatures)

        return codes.map { code ->
            ParsedExpressSms(
                pickupCode = code,
                station = station,
                carrier = carrier,
                platform = platform,
                trackingTail = trackingTail,
                rawSms = original,
            )
        }
    }

    /**
     * 批量解析用户粘贴的文本（可包含单条或多条换行分隔的短信）。
     */
    fun parseBatch(rawText: String): List<ParsedExpressSms> {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return emptyList()

        val blocks = splitSmsBlocks(trimmed)
        val results = mutableListOf<ParsedExpressSms>()
        val seen = LinkedHashSet<String>()

        for (block in blocks) {
            for (parsed in parse(block)) {
                val key = "${parsed.pickupCode.uppercase()}|${parsed.station}"
                if (seen.add(key)) {
                    results.add(parsed)
                }
            }
        }

        if (results.isEmpty() && blocks.size > 1) {
            for (parsed in parse(trimmed)) {
                val key = "${parsed.pickupCode.uppercase()}|${parsed.station}"
                if (seen.add(key)) {
                    results.add(parsed)
                }
            }
        }

        return results
    }

    /**
     * 将驿站名称规整为适合在校园地图检索的关键词（如 `盘城镇南信大气象谷驿站4号柜` -> `气象谷`）。
     */
    fun extractCampusMapQuery(station: String): String {
        val cleaned = station.trim()
        if (cleaned.isEmpty()) return ""
        val stripped = cleaned
            .replace(mapPrefixStripRegex, "")
            .replace(mapSuffixStripRegex, "")
            .replace(Regex("""^[东中西南北]苑"""), "")
            .trim()
        return if (stripped.length >= 2) stripped else cleaned
    }

    private fun splitSmsBlocks(text: String): List<String> {
        val lines = text.replace("\r\n", "\n").replace('\r', '\n').lines()
        val blocks = mutableListOf<String>()
        val current = StringBuilder()

        fun flush() {
            val block = current.toString().trim()
            if (block.isNotEmpty()) {
                blocks.add(block)
            }
            current.clear()
        }

        for (rawLine in lines) {
            val line = rawLine.trim()
            if (line.isEmpty()) {
                flush()
                continue
            }
            val startsNewSms = line.startsWith("【") || line.startsWith("[")
            if (startsNewSms && current.isNotEmpty()) {
                flush()
            }
            if (current.isNotEmpty()) {
                current.append('\n')
            }
            current.append(line)
        }
        flush()
        return blocks
    }

    private fun normalizeText(raw: String): String {
        return raw
            .replace('\u3000', ' ')
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .replace('－', '-')
            .replace('—', '-')
            .replace('–', '-')
            .replace('﹣', '-')
    }

    private fun extractSignatures(text: String): List<String> {
        return signatureRegex.findAll(text)
            .mapNotNull { match ->
                match.groupValues[1].ifBlank { match.groupValues[2] }.trim().takeIf { it.isNotEmpty() }
            }
            .toList()
    }

    private fun extractCarrierAndPlatform(
        signatures: List<String>,
        body: String,
        fullText: String,
    ): Pair<String, String> {
        val bodyCarrier = courierBrandRules.firstOrNull { rule ->
            rule.keywords.any { body.contains(it, ignoreCase = true) }
        }?.canonical
        val fullCarrier = bodyCarrier ?: courierBrandRules.firstOrNull { rule ->
            rule.keywords.any { fullText.contains(it, ignoreCase = true) }
        }?.canonical

        val detectedPlatform = platformRules.firstOrNull { rule ->
            signatures.any { sig -> rule.keywords.any { sig.contains(it, ignoreCase = true) } }
        }?.canonical ?: platformRules.firstOrNull { rule ->
            rule.keywords.any { fullText.contains(it, ignoreCase = true) }
        }?.canonical

        val carrier = fullCarrier
            ?: detectedPlatform
            ?: signatures.firstOrNull()
            ?: "快递包裹"

        val platform = if (detectedPlatform != null && detectedPlatform != carrier) {
            detectedPlatform
        } else {
            ""
        }

        return carrier to platform
    }

    private fun extractPickupCodes(
        normalized: String,
        hasExplicitCodeCue: Boolean,
    ): List<String> {
        val cleaned = urlRegex.replace(normalized, " ")
        val found = LinkedHashSet<String>()

        // 1. 显式“取件码/取货码/提货码/开箱码...”标签
        for (match in explicitLabelCodeRegex.findAll(cleaned)) {
            collectCodeCandidates(
                primary = match.groupValues[1],
                chained = match.groupValues[2],
                allowBareYearDigits = true,
                out = found,
            )
        }
        if (found.isNotEmpty()) return found.toList()

        // 2. 动词锚定“凭/可凭/请凭 ...”
        for (match in verbAnchoredCodeRegex.findAll(cleaned)) {
            val tailContext = cleaned.substring(match.range.last + 1).take(24)
            val primary = match.groupValues[1]
            val looksValidContext = primary.contains('-') ||
                hasExplicitCodeCue ||
                Regex("""(?:取件|取货|提取|领取|自提|开箱|到店|至|到)""").containsMatchIn(tailContext)
            if (looksValidContext) {
                collectCodeCandidates(
                    primary = primary,
                    chained = match.groupValues[2],
                    allowBareYearDigits = false,
                    out = found,
                )
            }
        }
        if (found.isNotEmpty()) return found.toList()

        // 3. 兜底：存在明显驿站/包裹语境时的独立货架号（如 12-3-4567、B2-1089）
        if (expressContextCueRegex.containsMatchIn(cleaned)) {
            for (match in standaloneHyphenCodeRegex.findAll(cleaned)) {
                val candidate = match.groupValues[1].trim()
                if (isValidPickupCode(candidate, allowBareYearDigits = false)) {
                    found.add(candidate)
                }
            }
        }

        return found.toList()
    }

    private fun collectCodeCandidates(
        primary: String,
        chained: String,
        allowBareYearDigits: Boolean,
        out: MutableSet<String>,
    ) {
        val rawTokens = buildList {
            add(primary)
            if (chained.isNotBlank()) {
                addAll(chained.split(codeTokenSplitRegex))
            }
        }
        for (raw in rawTokens) {
            val token = raw.trim().trim(']', '】', ')', '）', '"', '”', '\'', '’')
            if (isValidPickupCode(token, allowBareYearDigits)) {
                out.add(token)
            }
        }
    }

    private fun isValidPickupCode(
        token: String,
        allowBareYearDigits: Boolean,
    ): Boolean {
        if (token.length !in 4..16) return false
        if (!token.any { it.isDigit() }) return false
        if (mobilePhoneLikeRegex.matches(token)) return false
        if (landlineLikeRegex.matches(token)) return false
        if (dateLikeRegex.matches(token)) return false
        if (timeRangeLikeRegex.matches(token)) return false

        if (token.contains('-')) {
            val parts = token.split('-')
            if (parts.any { it.isEmpty() }) return false
            if (parts.size == 2 && parts[0].length == 4 && parts[0].startsWith("20") && parts[1].length <= 2) {
                return false
            }
            return true
        }

        if (token.length !in 4..8) return false
        if (!allowBareYearDigits && token.length == 4 && (token.startsWith("202") || token.startsWith("203"))) {
            return false
        }
        return true
    }

    private fun extractStation(
        body: String,
        platform: String,
        carrier: String,
    ): String {
        val tierExtractors: List<() -> List<String>> = listOf(
            { arrivalStationRegex.findAll(body).map { it.groupValues[1] }.toList() },
            { labeledStationRegex.findAll(body).map { it.groupValues[1] }.toList() },
            { directionalStationRegex.findAll(body).map { it.groupValues[1] }.toList() },
            { nounPhraseStationRegex.findAll(body).map { it.groupValues[1] }.toList() },
        )

        for (extractor in tierExtractors) {
            val candidates = extractor()
                .mapNotNull(::sanitizeStationCandidate)
            if (candidates.isNotEmpty()) {
                return candidates.firstOrNull { locationKeywordRegex.containsMatchIn(it) }
                    ?: candidates.first()
            }
        }

        return platform.ifBlank {
            if (platformRules.any { it.canonical == carrier }) carrier else "待确认驿站"
        }
    }

    private fun sanitizeStationCandidate(raw: String): String? {
        var cleaned = raw.trim()
            .replace(stationStopTailRegex, "")
            .trim()
            .trim(':', '：', '，', ',', '。', '!', '！', '；', ';', '"', '“', '”', '\'', '‘', '’', '【', '】', '[', ']')
            .trim()

        // 去掉多余前缀词，如“您的”
        cleaned = cleaned.removePrefix("您的").trim()

        if (cleaned.length < 2 || cleaned.length > 42) return null
        if (cleaned in invalidStationExact) return null
        if (Regex("""^\d{1,2}[:：]\d{2}前?$""").matches(cleaned)) return null
        if (Regex("""^[0-9A-Za-z\-]+$""").matches(cleaned)) return null
        return cleaned
    }

    private fun extractTrackingTail(body: String): String {
        for (regex in trackingTailRegexes) {
            val match = regex.find(body)
            if (match != null) {
                return match.groupValues[1].trim()
            }
        }
        return ""
    }
}
