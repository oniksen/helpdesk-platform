package data.serializer

import data.dto.TaskStatusesMetaDto
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

internal object TaskStatusesMetaDtoSerializer : KSerializer<TaskStatusesMetaDto> {
    private val delegate = kotlinx.serialization.builtins.MapSerializer(
        kotlinx.serialization.serializer<String>(),
        kotlinx.serialization.serializer<String>(),
    )

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: TaskStatusesMetaDto) {
        delegate.serialize(encoder, value.values)
    }

    override fun deserialize(decoder: Decoder): TaskStatusesMetaDto {
        return TaskStatusesMetaDto(delegate.deserialize(decoder))
    }
}
