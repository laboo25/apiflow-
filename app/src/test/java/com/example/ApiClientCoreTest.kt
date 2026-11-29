package com.example

import com.example.core.model.AssertionKind
import com.example.core.model.AuthType
import com.example.core.model.BodyType
import com.example.core.model.HttpMethod
import com.example.core.model.KeyValueEntry
import com.example.core.model.ResponseAssertion
import com.example.core.network.CurlParser
import com.example.core.network.JsonSyntaxUtils
import com.example.core.network.VariableResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiClientCoreTest {

    @Test
    fun `variable resolver substitutes single and double braces`() {
        val vars = mapOf("base_url" to "https://api.example.com", "version" to "v2")
        val resolved = VariableResolver.resolve("{base_url}/{{version}}/users", vars)
        assertEquals("https://api.example.com/v2/users", resolved)
    }

    @Test
    fun `variable resolver builds final url with query params`() {
        val vars = mapOf("base_url" to "https://jsonplaceholder.typicode.com")
        val params = listOf(
            KeyValueEntry(key = "_limit", value = "5", enabled = true),
            KeyValueEntry(key = "ignored", value = "1", enabled = false),
        )
        val finalUrl = VariableResolver.buildFinalUrl("{base_url}/posts", params, vars)
        assertEquals("https://jsonplaceholder.typicode.com/posts?_limit=5", finalUrl)
    }

    @Test
    fun `curl parser extracts method headers bearer auth and json body`() {
        val cmd = """
            curl -X POST https://api.example.com/v1/charges \
              -H "Authorization: Bearer tok_123" \
              -H "X-Custom: abc" \
              -d '{"amount":4200,"currency":"usd"}'
        """.trimIndent()

        val draft = CurlParser.parseCurl(cmd)
        assertEquals(HttpMethod.POST, draft.method)
        assertEquals("https://api.example.com/v1/charges", draft.url)
        assertEquals(AuthType.BEARER, draft.auth.type)
        assertEquals("tok_123", draft.auth.bearerToken)
        assertEquals(BodyType.JSON, draft.bodyType)
        assertTrue(draft.headers.any { it.key == "X-Custom" && it.value == "abc" })
    }

    @Test
    fun `status timing and body assertions evaluate accurately`() {
        val body = """{"id": 101, "status": "ok"}"""
        val assertions = listOf(
            ResponseAssertion(kind = AssertionKind.STATUS_2XX),
            ResponseAssertion(kind = AssertionKind.STATUS_EQUALS, expected = "201"),
            ResponseAssertion(kind = AssertionKind.TIME_UNDER_MS, expected = "500"),
            ResponseAssertion(kind = AssertionKind.BODY_CONTAINS, expected = "\"status\": \"ok\""),
        )
        val results = JsonSyntaxUtils.evaluateAssertions(
            assertions = assertions,
            statusCode = 201,
            durationMs = 120,
            body = body,
            isJson = true,
        )
        assertEquals(4, results.size)
        assertTrue(results.all { it.passed })
        assertEquals("1.4 KB", JsonSyntaxUtils.formatSize(1434))
    }
}
