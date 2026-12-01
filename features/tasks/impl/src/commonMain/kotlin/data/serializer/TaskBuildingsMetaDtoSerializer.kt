package data.serializer

import data.dto.TaskBuildingsMetaDto
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

internal object TaskBuildingsMetaDtoSerializer : KSerializer<TaskBuildingsMetaDto> {
    private val delegate = kotlinx.serialization.builtins.MapSerializer(
        kotlinx.serialization.serializer<String>(),
        kotlinx.serialization.serializer<String>(),
    )

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: TaskBuildingsMetaDto) {
        delegate.serialize(encoder, value.values)
    }

    override fun deserialize(decoder: Decoder): TaskBuildingsMetaDto {
        return TaskBuildingsMetaDto(delegate.deserialize(decoder))
    }
}
