package com.example.jsync.core.helpers

import com.example.jsync.data.models.ApiErrorException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiErrorParsingTest {

    @Test
    fun parseErrorBodyMessage_extractsMessageFieldForNon409Errors() {
        val raw400 = """{"message":"Invalid or expired verification token"}"""
        val raw500 = """{"message":"Internal server error occurred"}"""

        assertEquals(
            "Invalid or expired verification token",
            RetryRequest.parseErrorBodyMessage(400, raw400),
        )
        assertEquals(
            "Internal server error occurred",
            RetryRequest.parseErrorBodyMessage(500, raw500),
        )
    }

    @Test
    fun parseErrorBodyMessage_preservesRawBodyFor409Conflict() {
        val raw409 = """{"detail":{"error":"Stale task","data":{"id":"t1"}}}"""
        assertEquals(raw409, RetryRequest.parseErrorBodyMessage(409, raw409))
    }

    @Test
    fun parseErrorBodyMessage_fallsBackToFastApi422OrDetailWhenMessageMissing() {
        val raw422 = """{"detail":[{"loc":["body","email"],"msg":"value is not a valid email address","type":"value_error"}]}"""
        val rawDetail = """{"detail":"Legacy error detail"}"""

        assertEquals(
            "value is not a valid email address",
            RetryRequest.parseErrorBodyMessage(422, raw422),
        )
        assertEquals(
            "Legacy error detail",
            RetryRequest.parseErrorBodyMessage(400, rawDetail),
        )
    }

    @Test
    fun isRetriableError_handlesApiErrorExceptionByStatusCode() {
        assertTrue(RetryRequest.isRetriableError(ApiErrorException(401, "Token expired")))
        assertTrue(RetryRequest.isRetriableError(ApiErrorException(408, "Request timeout")))
        assertTrue(RetryRequest.isRetriableError(ApiErrorException(500, "Server error")))
        assertFalse(RetryRequest.isRetriableError(ApiErrorException(400, "Bad request")))
        assertFalse(RetryRequest.isRetriableError(ApiErrorException(403, "Forbidden")))
        assertFalse(RetryRequest.isRetriableError(ApiErrorException(404, "Not found")))
        assertFalse(RetryRequest.isRetriableError(ApiErrorException(409, """{"detail":{}}""")))
        assertFalse(RetryRequest.isRetriableError(ApiErrorException(422, "Validation failed")))
    }
}
