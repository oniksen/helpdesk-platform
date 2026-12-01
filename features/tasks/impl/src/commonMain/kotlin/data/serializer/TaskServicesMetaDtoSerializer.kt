package data.serializer

import data.dto.TaskServiceMetaDto
import data.dto.TaskServicesMetaDto
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

object TaskServicesMetaDtoSerializer : KSerializer<TaskServicesMetaDto> {
    private val delegate = kotlinx.serialization.builtins.ListSerializer(TaskServiceMetaDto.serializer())

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: TaskServicesMetaDto) {
        delegate.serialize(encoder, value.values)
    }

    override fun deserialize(decoder: Decoder): TaskServicesMetaDto {
        return TaskServicesMetaDto(delegate.deserialize(decoder))
    }
}
