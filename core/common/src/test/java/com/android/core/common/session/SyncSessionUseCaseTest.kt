package com.android.core.common.session

import com.android.core.common.Resource
import com.android.core.common.user.UserRepository
import com.android.core.common.user.model.CurrentUser
import com.android.core.common.user.model.SessionAccess
import com.android.core.common.user.model.UserInfo
import com.android.core.common.user.model.UserProfile
import com.android.core.common.user.model.UserType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The one replacement for `GET /api/auth/get-session`, which the splash, Beranda, the sign-in
 * screen and the letter list each called to answer the same two questions: who is signed in, and
 * what may they do. That endpoint is Better Auth's own and answers 401 to an OAuth access token
 * since SG-4, so the answer now comes from two Core routes — `GET api/users/me` for the identity
 * and `GET api/users/me/session` (SG-65) for the permissions — and is stored as one.
 */
class SyncSessionUseCaseTest {

    private val users = mockk<UserRepository>()
    private val session = mockk<SessionRepository>(relaxed = true)
    private val useCase = SyncSessionUseCase(users, session)

    private fun user() = CurrentUser(
        user = UserInfo(
            id = "user-1",
            name = "Budi Santoso",
            nickname = "Budi",
            email = "budi@sman1samarinda.sch.id",
            image = "avatar/user-1.png",
            emailVerified = true,
            active = true,
            secondaryEmail = null,
            createdAt = null,
            updatedAt = null,
        ),
        profile = UserProfile.General,
        type = UserType.TEACHER,
    )

    private fun access(permissions: List<String>) = SessionAccess(
        roles = listOf("Guru"),
        permissions = permissions,
        isHomeroomTeacher = false,
    )

    private fun bothReadsSucceed(permissions: List<String> = listOf("submit:letter")) {
        coEvery { users.getCurrentUser(any()) } returns Resource.Success(user())
        coEvery { users.getSessionAccess() } returns Resource.Success(access(permissions))
    }

    @Test
    fun `the identity behind the session is written where every screen reads it`() = runTest {
        bothReadsSucceed()

        useCase()

        coVerify(exactly = 1) {
            session.saveIdentity(
                userId = "user-1",
                userName = "Budi Santoso",
                userEmail = "budi@sman1samarinda.sch.id",
                userProfile = "avatar/user-1.png",
                userType = "TEACHER",
            )
        }
    }

    /** Past the cache by default: the point of the call is to notice a change made on the web. */
    @Test
    fun `the read goes to the server, not to the cached copy`() = runTest {
        bothReadsSucceed()

        useCase()

        coVerify(exactly = 1) { users.getCurrentUser(true) }
    }

    @Test
    fun `permissions the server reports are stored`() = runTest {
        bothReadsSucceed(permissions = listOf("submit:letter", "read:schedule"))

        useCase()

        coVerify(exactly = 1) {
            session.savePermissions(listOf("submit:letter", "read:schedule"))
        }
    }

    /**
     * The route answers for every account, so an empty list is the server saying "nothing" — an
     * account whose last role expired must lose its tiles, not keep them until the next sign-in.
     */
    @Test
    fun `an account with no permissions has the stored ones cleared`() = runTest {
        bothReadsSucceed(permissions = emptyList())

        useCase()

        coVerify(exactly = 1) { session.savePermissions(emptyList()) }
    }

    @Test
    fun `the identity is what the caller gets back`() = runTest {
        bothReadsSucceed()

        val result = useCase()

        assertTrue(result is Resource.Success)
        assertEquals("user-1", result.data?.user?.id)
    }

    @Test
    fun `a failed identity read writes nothing and hands the failure back`() = runTest {
        coEvery { users.getCurrentUser(any()) } returns Resource.Error("Masalah koneksi internet")

        val result = useCase()

        assertTrue(result is Resource.Error)
        assertEquals("Masalah koneksi internet", result.message)
        coVerify(exactly = 0) { users.getSessionAccess() }
        coVerify(exactly = 0) { session.saveIdentity(any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { session.savePermissions(any()) }
    }

    /**
     * Better a stale permission set than an empty one: wiping it would hide the letter button from
     * someone who is merely offline. The identity is still recorded — it was read successfully and
     * is no less true for the second call failing.
     */
    @Test
    fun `a failed access read leaves the stored permissions alone and fails the sync`() = runTest {
        coEvery { users.getCurrentUser(any()) } returns Resource.Success(user())
        coEvery { users.getSessionAccess() } returns Resource.Error("Masalah koneksi internet")

        val result = useCase()

        assertTrue(result is Resource.Error)
        assertEquals("Masalah koneksi internet", result.message)
        coVerify(exactly = 1) { session.saveIdentity(any(), any(), any(), any(), any()) }
        coVerify(exactly = 0) { session.savePermissions(any()) }
    }
}
