package com.sis.backend.serializer

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.math.BigDecimal

object RequestBigDecimalSerializer : KSerializer<BigDecimal> {
	override val descriptor: SerialDescriptor =
		PrimitiveSerialDescriptor("RequestBigDecimal", PrimitiveKind.STRING)

	override fun serialize(encoder: Encoder, value: BigDecimal) {
		encoder.encodeString(value.toPlainString())
	}

	override fun deserialize(decoder: Decoder): BigDecimal {
		if (decoder !is JsonDecoder) {
			throw SerializationException("BigDecimal chỉ hỗ trợ JSON.")
		}
		val primitive = decoder.decodeJsonElement() as? JsonPrimitive
			?: throw SerializationException("Giá trị BigDecimal không hợp lệ.")
		val value = primitive.contentOrNull
			?: throw SerializationException("Giá trị BigDecimal không hợp lệ.")
		return try {
			BigDecimal(value)
		} catch (e: NumberFormatException) {
			throw SerializationException("Giá trị BigDecimal không hợp lệ: $value", e)
		}
	}
}
