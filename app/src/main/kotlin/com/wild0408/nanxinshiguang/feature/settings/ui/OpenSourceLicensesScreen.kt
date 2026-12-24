package com.wild0408.nanxinshiguang.feature.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Composable
fun OpenSourceLicensesScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val libraries = remember(context) {
        runCatching {
            val text = context.assets.open("aboutlibraries.json").bufferedReader().use { it.readText() }
            val root = Json.parseToJsonElement(text).jsonObject
            val licenseMap = root["licenses"]?.jsonObject?.mapValues { (_, v) ->
                v.jsonObject["name"]?.jsonPrimitive?.content ?: ""
            }.orEmpty()
            root["libraries"]?.jsonArray.orEmpty().mapNotNull { elem ->
                val obj = elem.jsonObject
                val id = obj["uniqueId"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitive?.content ?: id
                val version = obj["artifactVersion"]?.jsonPrimitive?.content.orEmpty()
                val licNames = obj["licenses"]?.jsonArray.orEmpty()
                    .mapNotNull { licenseMap[it.jsonPrimitive.content] ?: it.jsonPrimitive.content }
                    .distinct()
                    .joinToString(" / ")
                OpenSourceLicenseItem(id = id, name = name, version = version, license = licNames)
            }.sortedBy { it.name.lowercase() }
        }.getOrDefault(emptyList())
    }

    OpenSourceLicensesContent(onBack = onBack, libraries = libraries)
}
