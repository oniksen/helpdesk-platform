package data.serializer

import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.format.Padding
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.SerializationException

internal object FlexibleLocalDateTimeSerializer : KSerializer<LocalDateTime> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("FlexibleLocalDateTime", PrimitiveKind.STRING)

    private val formats: List<kotlinx.datetime.format.DateTimeFormat<LocalDateTime>> = listOf(
        LocalDateTime.Format {
            year(); chars("-"); monthNumber(); chars("-");
            this@Format.day(padding = Padding.ZERO)
            chars("T"); hour(); chars(":"); minute(); chars(":"); second()
        },
        LocalDateTime.Format {
            year(); chars("-"); monthNumber(); chars("-");
            this@Format.day(padding = Padding.ZERO)
            chars(" "); hour(); chars(":"); minute(); chars(":"); second()
        },
        LocalDateTime.Format {
            this@Format.day(padding = Padding.ZERO)
            chars("."); monthNumber(); chars("."); year()
            chars(" "); hour(); chars(":"); minute(); chars(":"); second()
        },
        LocalDateTime.Format {
            this@Format.day(padding = Padding.ZERO)
            chars("/"); monthNumber(); chars("/"); year()
            chars(" "); hour(); chars(":"); minute(); chars(":"); second()
        },
        LocalDateTime.Format {
            year(); chars("-"); monthNumber(); chars("-");
            this@Format.day(padding = Padding.ZERO)
        },
        LocalDateTime.Format {
            this@Format.day(padding = Padding.ZERO)
            chars("."); monthNumber(); chars("."); year()
        },
        LocalDateTime.Format {
            this@Format.day(padding = Padding.ZERO)
            chars("/"); monthNumber(); chars("/"); year()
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
        try {
            return LocalDateTime.parse(text)
        } catch (_: Exception) {
        }
        throw SerializationException("Не удалось разобрать дату: $text")
    }
}
