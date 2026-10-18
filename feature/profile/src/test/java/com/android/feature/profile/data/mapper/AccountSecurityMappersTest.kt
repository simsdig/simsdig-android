package com.android.feature.profile.data.mapper

import com.android.feature.profile.data.mapper.AccountSecurityMappers.toHistory
import com.android.feature.profile.data.mapper.AccountSecurityMappers.toLinkedAccounts
import com.android.feature.profile.data.mapper.AccountSecurityMappers.toPasskeys
import com.android.feature.profile.data.mapper.AccountSecurityMappers.toSessions
import com.android.feature.profile.data.mapper.AccountSecurityMappers.toSignInMethod
import com.android.feature.profile.data.remote.dto.ActiveSessionListResponse
import com.android.feature.profile.data.remote.dto.LinkedAccountListResponse
import com.android.feature.profile.data.remote.dto.LoginHistoryListResponse
import com.android.feature.profile.data.remote.dto.PasskeyListResponse
import com.android.feature.profile.domain.model.DeviceKind
import com.android.feature.profile.domain.model.LinkProvider
import com.android.feature.profile.domain.model.SignInMethod
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** Against the payloads Core's OpenAPI documents for `/api/users/me/...`, read through Gson as Retrofit does. */
class AccountSecurityMappersTest {

    private val gson = Gson()

    private val sessionsPayload = """
        {"success":true,"message":"OK","meta":{},"errors":[],"result":[
          {"id":"s-1","current":true,"ip":"10.3.0.21","browserName":null,"osName":"Android",
           "deviceType":"mobile","deviceVendor":"Infinix","deviceModel":"X6739",
           "createdAt":"2026-10-15T03:00:00.000Z","updatedAt":"2026-10-18T02:00:00.000Z"},
          {"id":"s-2","current":false,"ip":"","browserName":"Chrome","osName":"Windows",
           "deviceType":null,"deviceVendor":null,"deviceModel":null,
           "createdAt":"2026-10-01T08:00:00+08:00","updatedAt":"2026-10-02T08:00:00+08:00"},
          {"id":"","current":false,"createdAt":"2026-10-01T00:00:00Z","updatedAt":"2026-10-01T00:00:00Z"},
          {"id":"s-4","current":false,"createdAt":"not a date","updatedAt":null}
        ]}
    """.trimIndent()

    @Test
    fun `a session payload maps with this phone marked and the empty address dropped`() {
        val sessions = gson.fromJson(sessionsPayload, ActiveSessionListResponse::class.java).result.toSessions()

        assertEquals(listOf("s-1", "s-2"), sessions.map { it.id })
        val phone = sessions[0]
        assertTrue(phone.current)
        assertEquals("Infinix X6739", phone.deviceLabel)
        assertEquals(DeviceKind.PHONE, phone.kind)
        assertEquals(Instant.parse("2026-10-15T03:00:00Z"), phone.signedInAt)

        val laptop = sessions[1]
        assertFalse(laptop.current)
        assertNull("Better Auth writes \"\" for no address, which is the same absence", laptop.ip)
        assertEquals("a desktop names no device, so the system names it", "Windows", laptop.deviceLabel)
        assertEquals(DeviceKind.COMPUTER, laptop.kind)
        assertEquals("an offset timestamp reads as the same instant", Instant.parse("2026-10-01T00:00:00Z"), laptop.signedInAt)
    }

    @Test
    fun `a passkey without a name stands in for one, and a never-used passkey has no last use`() {
        val payload = """
            {"success":true,"result":[
              {"id":"pk-1","name":"Laptop kantor","provider":"Windows Hello","createdAt":"2026-10-01T00:00:00Z","lastUsedAt":"2026-10-17T00:00:00Z"},
              {"id":"pk-2","name":null,"provider":"Google Password Manager","createdAt":"2026-10-02T00:00:00Z","lastUsedAt":null},
              {"id":"pk-3","name":"  ","provider":null,"createdAt":"2026-10-03T00:00:00Z","lastUsedAt":null}
            ]}
        """.trimIndent()

        val passkeys = gson.fromJson(payload, PasskeyListResponse::class.java).result.toPasskeys()

        assertEquals(listOf("Laptop kantor", "Google Password Manager", "Passkey tanpa nama"), passkeys.map { it.displayName })
        assertNull(passkeys[1].name)
        assertNull(passkeys[1].lastUsedAt)
        assertNull("a blank name is no name, so the rename field opens empty", passkeys[2].name)
    }

    @Test
    fun `linked accounts keep both links to one provider and drop a provider the app does not know`() {
        val payload = """
            {"success":true,"result":[
              {"provider":"google","email":"budi@gmail.com","linkedAt":"2026-09-01T00:00:00Z"},
              {"provider":"google","email":null,"linkedAt":"2026-09-02T00:00:00Z"},
              {"provider":"github","email":"budi@github.com","linkedAt":"2026-09-03T00:00:00Z"},
              {"provider":"apple","email":"x@privaterelay.appleid.com","linkedAt":"2026-09-04T00:00:00Z"}
            ]}
        """.trimIndent()

        val links = gson.fromJson(payload, LinkedAccountListResponse::class.java).result.toLinkedAccounts()

        assertEquals(listOf(LinkProvider.GOOGLE, LinkProvider.GOOGLE, LinkProvider.APPLE), links.map { it.provider })
        assertNull(links[1].email)
    }

    @Test
    fun `a history row maps with its method, and a row without a time is dropped`() {
        val payload = """
            {"success":true,"meta":{"page":1,"limit":20,"total":41},"result":[
              {"id":"h-1","userId":"u-1","email":"budi@sman1samarinda.sch.id","ip":"10.3.0.21","country":"ID",
               "browserName":null,"osName":"Android","osVersion":"14","deviceType":"mobile",
               "deviceVendor":"Infinix","deviceModel":"X6739","method":"passkey","isBot":false,
               "timestamp":"2026-10-18T01:00:00.000Z"},
              {"id":"h-2","osName":"Windows","osVersion":"11","method":null,"timestamp":"2026-10-17T01:00:00Z"},
              {"id":"h-3","method":"password","timestamp":null}
            ]}
        """.trimIndent()

        val response = gson.fromJson(payload, LoginHistoryListResponse::class.java)
        val entries = response.result.toHistory()

        assertEquals(41, response.meta?.total)
        assertEquals(listOf("h-1", "h-2"), entries.map { it.id })
        assertEquals(SignInMethod.PASSKEY, entries[0].method)
        assertEquals("Infinix X6739", entries[0].deviceLabel)
        assertNull("a row from before the method was tracked has none", entries[1].method)
        assertEquals("the version joins the system when there is no device", "Windows 11", entries[1].deviceLabel)
    }

    @Test
    fun `the old email label still reads as a password sign-in`() {
        assertEquals(SignInMethod.PASSWORD, "email".toSignInMethod())
        assertEquals(SignInMethod.PASSWORD, "password".toSignInMethod())
        assertEquals(SignInMethod.GOOGLE, " Google ".toSignInMethod())
        assertEquals(SignInMethod.APPLE, "apple".toSignInMethod())
        assertNull("magic-link".toSignInMethod())
        assertNull(null.toSignInMethod())
    }
}
