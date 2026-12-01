package data.serializer

import data.dto.TaskCategoriesMetaDto
import data.dto.TaskCategoryMetaDto
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

internal object TaskCategoriesMetaDtoSerializer : KSerializer<TaskCategoriesMetaDto> {
    private val delegate = kotlinx.serialization.builtins.MapSerializer(
        kotlinx.serialization.serializer<String>(),
        TaskCategoryMetaDto.serializer(),
    )

    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: TaskCategoriesMetaDto) {
        delegate.serialize(encoder, value.values)
    }

    override fun deserialize(decoder: Decoder): TaskCategoriesMetaDto {
        return TaskCategoriesMetaDto(delegate.deserialize(decoder))
    }
}
