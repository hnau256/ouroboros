package org.hnau.ouroboros.koog

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.hnau.ouroboros.dialog.api.tool.LlmDescription
import kotlin.test.Test
import kotlin.test.assertEquals

internal class JsonSchemaTest {

    @Serializable
    private data class SchemaArgument(
        @LlmDescription("The content")
        val content: String,
        val count: Int = 0,
    )

    @Test
    fun `json schema includes field descriptions and required fields`() {
        val schema = SchemaArgument.serializer().descriptor.toJsonSchema()
        val properties = schema.getValue("properties").jsonObject
        val content = properties.getValue("content").jsonObject
        assertEquals("The content", content.getValue("description").jsonPrimitive.content)
        val required = schema.getValue("required").jsonArray
        assertEquals(listOf("content"), required.map { it.jsonPrimitive.content })
    }
}
