package com.android.core.common.user.mapper

import com.android.core.common.user.remote.dto.response.GetSessionAccessResponse
import com.android.core.common.user.remote.dto.response.SessionAccessResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `GET api/users/me/session` (SG-65) is the only place an OAuth session can learn its permissions,
 * so the mapper has to hand the list through untouched — the `action:subject` strings are matched
 * verbatim by `Ability` — and absorb every nullable the DTO declares, as every mapper here does.
 */
class SessionAccessMapperTest {

    @Test
    fun `the three access facts come through as the server sent them`() {
        val response = GetSessionAccessResponse(
            success = true,
            result = SessionAccessResult(
                roles = listOf("Guru", "Wali Kelas"),
                permissions = listOf("submit:letter", "read:schedule", "manage:attendance"),
                isHomeroomTeacher = true,
            ),
        )

        val access = SessionAccessMapper.toDomain(response)!!

        assertEquals(listOf("Guru", "Wali Kelas"), access.roles)
        assertEquals(listOf("submit:letter", "read:schedule", "manage:attendance"), access.permissions)
        assertTrue(access.isHomeroomTeacher)
    }

    @Test
    fun `an account with no roles maps to empty lists rather than nulls`() {
        val response = GetSessionAccessResponse(
            success = true,
            result = SessionAccessResult(roles = null, permissions = null, isHomeroomTeacher = null),
        )

        val access = SessionAccessMapper.toDomain(response)!!

        assertTrue(access.roles.isEmpty())
        assertTrue(access.permissions.isEmpty())
        assertFalse(access.isHomeroomTeacher)
    }

    @Test
    fun `a null entry inside a list is dropped, not carried as a permission`() {
        val response = GetSessionAccessResponse(
            success = true,
            result = SessionAccessResult(
                roles = listOf("Siswa", null),
                permissions = listOf(null, "submit:letter"),
                isHomeroomTeacher = false,
            ),
        )

        val access = SessionAccessMapper.toDomain(response)!!

        assertEquals(listOf("Siswa"), access.roles)
        assertEquals(listOf("submit:letter"), access.permissions)
    }

    @Test
    fun `a body without a result is a parse failure, not an account with nothing`() {
        assertNull(SessionAccessMapper.toDomain(GetSessionAccessResponse(success = true, result = null)))
    }
}
