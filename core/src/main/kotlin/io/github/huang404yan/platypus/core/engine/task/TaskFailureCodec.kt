package io.github.huang404yan.platypus.core.engine.task

import io.github.huang404yan.platypus.core.contract.task.TaskFailure
import io.github.huang404yan.platypus.core.contract.task.TaskKind
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** 最近任务失败摘要的落盘格式：读不出来就按空表处理，不让诊断数据把任务带崩。 */
object TaskFailureCodec {
    fun encode(items: List<TaskFailure>): String = buildJsonArray {
        items.forEach { failure ->
            add(
                buildJsonObject {
                    put("kind", failure.kind.name)
                    put("title", failure.title)
                    put("stage", failure.stage)
                    put("message", failure.message)
                    failure.cause?.let { put("cause", it) }
                    failure.hint?.let { put("hint", it) }
                    put("atMillis", failure.atMillis)
                },
            )
        }
    }.toString()

    fun decode(raw: String): List<TaskFailure> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = Json.parseToJsonElement(raw) as? JsonArray ?: return emptyList()
            array.mapNotNull { element ->
                val obj = element as? JsonObject ?: return@mapNotNull null
                val message = obj.text("message") ?: return@mapNotNull null
                TaskFailure(
                    kind = obj.text("kind")?.let { name -> TaskKind.entries.firstOrNull { it.name == name } }
                        ?: TaskKind.OTHER,
                    title = obj.text("title").orEmpty(),
                    stage = obj.text("stage").orEmpty(),
                    message = message,
                    cause = obj.text("cause"),
                    hint = obj.text("hint"),
                    atMillis = obj.long("atMillis"),
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

    private fun JsonObject.long(key: String): Long = (this[key] as? JsonPrimitive)?.longOrNull ?: 0L
}
