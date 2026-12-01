package data.dto

import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.KSerializer

import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.SerializationException

object FlexibleLocalDateTimeSerializer : KSerializer<LocalDateTime> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleLocalDateTime", PrimitiveKind.STRING)

    private val formats: List<kotlinx.datetime.format.DateTimeFormat<LocalDateTime>> = listOf(
        // ISO with T separator
        LocalDateTime.Format {
            year(); chars("-"); monthNumber(); chars("-"); dayOfMonth()
            chars("T"); hour(); chars(":"); minute(); chars(":"); second()
        },
        // yyyy-MM-dd HH:mm:ss
        LocalDateTime.Format {
            year(); chars("-"); monthNumber(); chars("-"); dayOfMonth()
            chars(" "); hour(); chars(":"); minute(); chars(":"); second()
        },
        // dd.MM.yyyy HH:mm:ss
        LocalDateTime.Format {
            dayOfMonth(); chars("."); monthNumber(); chars("."); year()
            chars(" "); hour(); chars(":"); minute(); chars(":"); second()
        },
        // dd/MM/yyyy HH:mm:ss
        LocalDateTime.Format {
            dayOfMonth(); chars("/"); monthNumber(); chars("/"); year()
            chars(" "); hour(); chars(":"); minute(); chars(":"); second()
        },
        // yyyy-MM-dd (date only)
        LocalDateTime.Format {
            year(); chars("-"); monthNumber(); chars("-"); dayOfMonth()
        },
        // dd.MM.yyyy (date only)
        LocalDateTime.Format {
            dayOfMonth(); chars("."); monthNumber(); chars("."); year()
        },
        // dd/MM/yyyy (date only)
        LocalDateTime.Format {
            dayOfMonth(); chars("/"); monthNumber(); chars("/"); year()
        },
    )

    override fun serialize(encoder: Encoder, value: LocalDateTime) {
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): LocalDateTime {
        val text = decoder.decodeString().trim()
        if (text.isEmpty()) throw SerializationException("Пустая дата")
        for (format in formats) {
            try {
                return format.parse(text)
            } catch (_: Exception) {
            }
        }
        // Last resort: ISO parse
        try {
            return LocalDateTime.parse(text)
        } catch (_: Exception) {
        }
        throw SerializationException("Не удалось разобрать дату: $text")
    }
}
