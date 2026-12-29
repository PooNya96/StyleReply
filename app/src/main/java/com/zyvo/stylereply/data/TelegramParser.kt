package com.zyvo.stylereply.data

import com.fasterxml.jackson.core.JsonFactory
import com.fasterxml.jackson.core.JsonParser
import com.fasterxml.jackson.core.JsonToken
import com.zyvo.stylereply.data.db.MessagePair
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream

data class RawMessage(val from: String, val text: String, val ts: Long)

object TelegramParser {

    /** Streams result.json — safe for exports of hundreds of megabytes. */
    suspend fun parse(input: InputStream): List<RawMessage> = withContext(Dispatchers.IO) {
        val factory = JsonFactory()
        val result = mutableListOf<RawMessage>()
        factory.createParser(input).use { p ->
            while (p.nextToken() != null) {
                if (p.currentToken() == JsonToken.FIELD_NAME && p.currentName() == "messages") {
                    p.nextToken()
                    if (p.currentToken() == JsonToken.START_ARRAY) {
                        while (p.nextToken() != JsonToken.END_ARRAY) {
                            if (p.currentToken() == JsonToken.START_OBJECT) {
                                readMessage(p)?.let { result.add(it) }
                            }
                        }
                    }
                    break
                }
            }
        }
        result.sortedBy { it.ts }
    }

    /** Two most frequent senders = the two participants of a personal chat. */
    fun detectParticipants(messages: List<RawMessage>): List<String> =
        messages.groupingBy { it.from }.eachCount()
            .entries.sortedByDescending { it.value }
            .take(2)
            .map { it.key }

    /** Builds ordered "она -> я" pairs from a chosen sender name. */
    fun extractPairs(
        messages: List<RawMessage>,
        herName: String,
        source: String = "telegram_json"
    ): List<MessagePair> {
        val out = mutableListOf<MessagePair>()
        var pendingHer: StringBuilder? = null
        var pendingTs = 0L

        for (m in messages) {
            val isHer = m.from == herName
            val isMe = m.from != herName && m.from.isNotEmpty() && herName.isNotEmpty()
            if (isHer) {
                if (pendingHer == null) {
                    pendingHer = StringBuilder(m.text)
                    pendingTs = m.ts
                } else {
                    pendingHer.append('\n').append(m.text)
                }
            } else if (isMe && pendingHer != null) {
                val gapOk = pendingTs == 0L || m.ts == 0L || (m.ts - pendingTs) in 0..86_400
                if (gapOk) {
                    val her = pendingHer.toString().trim()
                    if (her.isNotEmpty() && m.text.isNotEmpty()) {
                        out.add(MessagePair(herMessage = her, myReply = m.text.trim(), source = source))
                    }
                }
                pendingHer = null
            }
        }
        return out
    }

    private fun readMessage(p: JsonParser): RawMessage? {
        var from: String? = null
        var type: String? = null
        var text: String? = null
        var emoji: String? = null
        var ts = 0L

        while (p.nextToken() != JsonToken.END_OBJECT) {
            val field = p.currentName() ?: continue
            p.nextToken()
            when (field) {
                "from" -> if (p.currentToken() == JsonToken.VALUE_STRING) from = p.text
                "type" -> if (p.currentToken() == JsonToken.VALUE_STRING) type = p.text
                "date_unixtime" -> if (p.currentToken() == JsonToken.VALUE_STRING) ts = p.text.toLongOrNull() ?: 0L
                "sticker_emoji" -> if (p.currentToken() == JsonToken.VALUE_STRING) emoji = p.text
                "text" -> text = when (p.currentToken()) {
                    JsonToken.VALUE_STRING -> p.text
                    JsonToken.START_ARRAY -> {
                        val sb = StringBuilder()
                        while (p.nextToken() != JsonToken.END_ARRAY) {
                            if (p.currentToken() == JsonToken.START_OBJECT) {
                                while (p.nextToken() != JsonToken.END_OBJECT) {
                                    val k = p.currentName()
                                    p.nextToken()
                                    if (k == "text" && p.currentToken() == JsonToken.VALUE_STRING) {
                                        sb.append(p.text)
                                    } else {
                                        p.skipChildren()
                                    }
                                }
                            }
                        }
                        sb.toString()
                    }
                    else -> {
                        p.skipChildren()
                        null
                    }
                }
                else -> p.skipChildren()
            }
        }
        if (type != null && type != "message") return null
        val body = (text ?: emoji ?: "").trim()
        return if (body.isEmpty()) null else RawMessage(from ?: "", body, ts)
    }
}
