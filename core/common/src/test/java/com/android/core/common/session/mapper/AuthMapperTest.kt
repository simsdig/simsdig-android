package com.android.core.common.session.mapper

import com.android.core.common.session.remote.dto.response.Session
import com.android.core.common.session.remote.dto.response.SessionResponse
import com.android.core.common.session.remote.dto.response.UserAuth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * `GET /api/auth/get-session` is the only place the app learns who it is signed in as and what that
 * account may do, so a field silently dropped here does not fail — it just removes a menu.
 *
 * Both halves are optional in the DTO and both are optional in the domain model, so the mapper's
 * whole job is a field-by-field copy that keeps nulls as nulls.
 */
class AuthMapperTest {

    @Test
    fun `every session field is carried across`() {
        val mapped = AuthMapper.toDomain(
            SessionResponse(
                session = Session(
                    createdAt = "2026-08-01T00:00:00Z",
                    ipAddress = "103.16.20.11",
                    userAgent = "SIMS/2.1.2 (Android 14)",
                    id = "s1",
                    userId = "u1",
                    expiresAt = "2026-09-01T00:00:00Z",
                    token = "bearer-123",
                    updatedAt = "2026-08-20T00:00:00Z",
                ),
                user = null,
            ),
        )

        val session = requireNotNull(mapped.session)
        assertEquals("103.16.20.11", session.ipAddress)
        assertEquals("SIMS/2.1.2 (Android 14)", session.userAgent)
        assertEquals("s1", session.id)
        assertEquals("u1", session.userId)
        assertEquals("2026-09-01T00:00:00Z", session.expiresAt)
        assertEquals("bearer-123", session.token)
    }

    @Test
    fun `every user field is carried across, permissions and roles included`() {
        val mapped = AuthMapper.toDomain(
            SessionResponse(
                session = null,
                user = UserAuth(
                    emailVerified = true,
                    image = "core/avatars/u1.jpg",
                    createdAt = "2026-08-01T00:00:00Z",
                    secondaryEmail = "budi.pribadi@gmail.com",
                    permissions = listOf("manage:all", "read:letter"),
                    roles = listOf("admin", "teacher"),
                    name = "Budi",
                    active = true,
                    id = "u1",
                    email = "budi@sman1samarinda.sch.id",
                    updatedAt = "2026-08-20T00:00:00Z",
                ),
            ),
        )

        val user = requireNotNull(mapped.user)
        assertEquals(true, user.emailVerified)
        assertEquals("core/avatars/u1.jpg", user.image)
        assertEquals("budi.pribadi@gmail.com", user.secondaryEmail)
        assertEquals(listOf("manage:all", "read:letter"), user.permissions)
        assertEquals(listOf("admin", "teacher"), user.roles)
        assertEquals("Budi", user.name)
        assertEquals(true, user.active)
        assertEquals("u1", user.id)
        assertEquals("budi@sman1samarinda.sch.id", user.email)
    }

    /**
     * The flags stay nullable rather than defaulting to false. "Not stated" and "stated as false"
     * are different answers here — an account whose `active` the payload omitted must not read as
     * deactivated.
     */
    @Test
    fun `a null field stays null instead of becoming a default`() {
        val mapped = AuthMapper.toDomain(
            SessionResponse(session = Session(), user = UserAuth()),
        )

        val session = requireNotNull(mapped.session)
        assertNull(session.id)
        assertNull(session.token)
        assertNull(session.expiresAt)

        val user = requireNotNull(mapped.user)
        assertNull(user.id)
        assertNull(user.name)
        assertNull(user.emailVerified)
        assertNull(user.active)
        assertNull(user.permissions)
        assertNull(user.roles)
    }

    /**
     * A permission list the backend wrote with a hole in it keeps the hole: the domain type is
     * `List<String?>?`, and it is [com.android.core.common.access.Ability] that discards what it
     * cannot parse. Mapping is not the place that decides.
     */
    @Test
    fun `a permission list containing a null entry is passed through as it arrived`() {
        val mapped = AuthMapper.toDomain(
            SessionResponse(user = UserAuth(permissions = listOf("read:letter", null))),
        )

        assertEquals(listOf("read:letter", null), mapped.user?.permissions)
    }

    @Test
    fun `each half is absent on its own when the payload omits it`() {
        assertNull(AuthMapper.toDomain(SessionResponse(session = null, user = UserAuth(id = "u1"))).session)
        assertNull(AuthMapper.toDomain(SessionResponse(session = Session(id = "s1"), user = null)).user)

        val empty = AuthMapper.toDomain(SessionResponse())
        assertNull(empty.session)
        assertNull(empty.user)
    }
}
