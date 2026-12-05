package com.snerksss.kochbuch

import com.snerksss.kochbuch.data.RegisterRequest
import com.snerksss.kochbuch.data.RegistrationKeyInfo
import com.snerksss.kochbuch.data.ValidateRegistrationKeyRequest
import com.snerksss.kochbuch.data.ValidateRegistrationKeyResponse
import com.snerksss.kochbuch.data.parseApiErrorDetail
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RegistrationModelsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Test
    fun validateRegistrationKeyRequest_serializesSnakeCase() {
        val encoded = json.encodeToString(
            ValidateRegistrationKeyRequest.serializer(),
            ValidateRegistrationKeyRequest("7H4K-9M2P-Q8RX")
        )
        assertEquals("""{"registration_key":"7H4K-9M2P-Q8RX"}""", encoded)
    }

    @Test
    fun validateRegistrationKeyResponse_deserializes() {
        val payload = """
            {
              "registration_token": "jwt.token.value",
              "expires_at": "2026-12-05T11:20:00Z"
            }
        """.trimIndent()
        val parsed = json.decodeFromString(ValidateRegistrationKeyResponse.serializer(), payload)
        assertEquals("jwt.token.value", parsed.registrationToken)
        assertEquals("2026-12-05T11:20:00Z", parsed.expiresAt)
    }

    @Test
    fun registerRequest_serializesWithAndWithoutHouseholdName() {
        val withHousehold = json.encodeToString(
            RegisterRequest.serializer(),
            RegisterRequest(
                registrationToken = "jwt-step-1",
                email = "user@example.com",
                password = "mindestens8Zeichen",
                displayName = "Lena",
                householdName = "Unser Kochbuch"
            )
        )
        assertTrue(withHousehold.contains(""""registration_token":"jwt-step-1""""))
        assertTrue(withHousehold.contains(""""display_name":"Lena""""))
        assertTrue(withHousehold.contains(""""household_name":"Unser Kochbuch""""))

        val withoutHousehold = json.encodeToString(
            RegisterRequest.serializer(),
            RegisterRequest(
                registrationToken = "jwt-step-1",
                email = "user@example.com",
                password = "mindestens8Zeichen",
                displayName = "Lena",
                householdName = null
            )
        )
        assertTrue(withoutHousehold.contains(""""registration_token":"jwt-step-1""""))
        assertFalse(withoutHousehold.contains("household_name"))
    }

    @Test
    fun registrationKeyInfo_deserializes() {
        val payload = """
            {
              "registration_key": "7H4K-9M2P-Q8RX",
              "created_at": "2026-12-05T11:05:00Z",
              "used_count": 3
            }
        """.trimIndent()
        val info = json.decodeFromString(RegistrationKeyInfo.serializer(), payload)
        assertEquals("7H4K-9M2P-Q8RX", info.registrationKey)
        assertEquals("2026-12-05T11:05:00Z", info.createdAt)
        assertEquals(3, info.usedCount)
    }

    @Test
    fun parseApiErrorDetail_handlesStringArrayAndMalformed() {
        val stringDetail = """{"detail":"Ungültiger oder bereits verwendeter Einmal-Key"}"""
        assertEquals(
            "Ungültiger oder bereits verwendeter Einmal-Key",
            parseApiErrorDetail(json, stringDetail)
        )

        val arrayDetail = """
            {
              "detail": [
                {"loc": ["body", "password"], "msg": "String should have at least 8 characters", "type": "string_too_short"},
                {"loc": ["body", "email"], "msg": "value is not a valid email address", "type": "value_error"}
              ]
            }
        """.trimIndent()
        assertEquals(
            "String should have at least 8 characters, value is not a valid email address",
            parseApiErrorDetail(json, arrayDetail)
        )

        assertNull(parseApiErrorDetail(json, ""))
        assertNull(parseApiErrorDetail(json, "not-json"))
        assertNull(parseApiErrorDetail(json, """{"detail":""}"""))
    }
}
