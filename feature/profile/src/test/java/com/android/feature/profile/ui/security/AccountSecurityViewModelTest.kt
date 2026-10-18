package com.android.feature.profile.ui.security

import com.android.core.common.Resource
import com.android.core.common.SchoolProvider
import com.android.core.common.session.SessionRepository
import com.android.core.common.session.SignOutUseCase
import com.android.feature.profile.FakeAccountSecurityRepository
import com.android.feature.profile.activeSession
import com.android.feature.profile.domain.model.LinkProvider
import com.android.feature.profile.domain.usecase.DeletePasskeyUseCase
import com.android.feature.profile.domain.usecase.GetActiveSessionsUseCase
import com.android.feature.profile.domain.usecase.GetLinkedAccountsUseCase
import com.android.feature.profile.domain.usecase.GetPasskeysUseCase
import com.android.feature.profile.domain.usecase.RenamePasskeyUseCase
import com.android.feature.profile.domain.usecase.RevokeOtherSessionsUseCase
import com.android.feature.profile.domain.usecase.RevokeSessionUseCase
import com.android.feature.profile.linkedAccount
import com.android.feature.profile.passkey
import com.android.feature.profile.record
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountSecurityViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeAccountSecurityRepository()
    private val signOut = mockk<SignOutUseCase>()
    private val session = mockk<SessionRepository>(relaxed = true)
    private var baseUrl: String? = "https://sman1samarinda.simsdig.id/"

    private val phone = activeSession(id = "s-1", current = true)
    private val laptop = activeSession(id = "s-2", vendor = null, model = null, osName = "Windows", browserName = "Chrome")

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        coEvery { signOut() } returns Resource.Success(true)
        repository.sessions = Resource.Success(listOf(phone, laptop))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        SchoolProvider.setCurrentBaseUrl(null)
    }

    private fun TestScope.loaded(): AccountSecurityViewModel {
        val vm = AccountSecurityViewModel(
            getActiveSessions = GetActiveSessionsUseCase(repository),
            revokeSession = RevokeSessionUseCase(repository),
            revokeOtherSessions = RevokeOtherSessionsUseCase(repository),
            getPasskeys = GetPasskeysUseCase(repository),
            renamePasskey = RenamePasskeyUseCase(repository),
            deletePasskey = DeletePasskeyUseCase(repository),
            getLinkedAccounts = GetLinkedAccountsUseCase(repository),
            signOutUseCase = signOut,
            sessionRepository = session,
            schoolBaseUrl = { baseUrl },
        )
        vm.onResume()
        advanceUntilIdle()
        return vm
    }

    // ---- loading ----

    @Test
    fun `the first resume loads all three lists side by side`() = runTest {
        repository.passkeys = Resource.Success(listOf(passkey()))
        repository.linkedAccounts = Resource.Success(listOf(linkedAccount()))

        val state = loaded().uiState.value

        assertFalse(state.isLoading)
        assertNull(state.error)
        assertEquals(listOf("s-1", "s-2"), state.sessions.map { it.id })
        assertTrue(state.hasOtherSessions)
        assertEquals(listOf("pk-1"), state.passkeys?.map { it.id })
        assertEquals("Terhubung · budi@gmail.com", SecurityFormat.linkStatus(state.linksFor(LinkProvider.GOOGLE)))
        assertEquals("Belum terhubung", SecurityFormat.linkStatus(state.linksFor(LinkProvider.APPLE)))
    }

    @Test
    fun `a school whose server has no passkey or link route hides those sections`() = runTest {
        repository.passkeys = Resource.Success(null)
        repository.linkedAccounts = Resource.Success(null)

        val state = loaded().uiState.value

        assertFalse(state.showPasskeys)
        assertFalse(state.showLinkedAccounts)
        assertEquals("the devices are still the screen", 2, state.sessions.size)
    }

    @Test
    fun `a session list that cannot load replaces the screen with the reason`() = runTest {
        repository.sessions = Resource.Error("Masalah koneksi internet")

        val state = loaded().uiState.value

        assertEquals("Masalah koneksi internet", state.error)
        assertFalse(state.isLoading)
    }

    @Test
    fun `a failed refresh after a good load keeps the rows and says so in a toast`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)
        repository.sessions = Resource.Error("Masalah koneksi internet")

        vm.onRefresh()
        advanceUntilIdle()

        assertNull(vm.uiState.value.error)
        assertEquals(2, vm.uiState.value.sessions.size)
        assertFalse(vm.uiState.value.isRefreshing)
        assertEquals(listOf(AccountSecurityEffect.ShowToast("Masalah koneksi internet", isError = true)), effects)
    }

    @Test
    fun `returning from the browser reads the passkey that was added there`() = runTest {
        val vm = loaded()
        repository.passkeys = Resource.Success(listOf(passkey(id = "pk-new")))

        vm.onResume()
        advanceUntilIdle()

        assertEquals(listOf("pk-new"), vm.uiState.value.passkeys?.map { it.id })
    }

    // ---- Perangkat ----

    @Test
    fun `signing another device out asks first, then drops its row`() = runTest {
        val vm = loaded()

        vm.onRevokeSessionClick(laptop)
        assertEquals(SecurityDialog.RevokeSession(laptop), vm.uiState.value.dialog)
        assertTrue("nothing is sent before the confirmation", repository.revokedSessions.isEmpty())

        vm.onConfirmRevokeSession()
        advanceUntilIdle()

        assertEquals(listOf("s-2"), repository.revokedSessions)
        assertEquals(listOf("s-1"), vm.uiState.value.sessions.map { it.id })
        assertNull(vm.uiState.value.dialog)
        assertFalse(vm.uiState.value.hasOtherSessions)
    }

    @Test
    fun `cancelling the confirmation sends nothing`() = runTest {
        val vm = loaded()

        vm.onRevokeSessionClick(laptop)
        vm.dismissDialog()
        vm.onConfirmRevokeSession()
        advanceUntilIdle()

        assertTrue(repository.revokedSessions.isEmpty())
        assertEquals(2, vm.uiState.value.sessions.size)
    }

    @Test
    fun `a revoke the server refused keeps the row and says why`() = runTest {
        repository.writeAnswer = Resource.Error("Sesi tidak ditemukan (E-000404)")
        val vm = loaded()
        val effects = record(vm.effect)

        vm.onRevokeSessionClick(laptop)
        vm.onConfirmRevokeSession()
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.sessions.size)
        assertEquals(listOf(AccountSecurityEffect.ShowToast("Sesi tidak ditemukan (E-000404)", isError = true)), effects)
        assertFalse(vm.uiState.value.isWorking)
    }

    /**
     * Ending the session this phone holds is the app's own sign-out, which revokes the refresh
     * token. Deleting the row through the sessions route as well would end the same grant twice.
     */
    @Test
    fun `signing this phone out from the list is the app's own sign-out`() = runTest {
        SchoolProvider.setCurrentBaseUrl("https://sman1samarinda.simsdig.id/")
        val vm = loaded()
        val effects = record(vm.effect)

        vm.onRevokeSessionClick(phone)
        vm.onConfirmRevokeSession()
        advanceUntilIdle()

        coVerify(exactly = 1) { signOut() }
        coVerify { session.clearSession() }
        assertNull(SchoolProvider.getCurrentBaseUrl())
        assertTrue("the sessions route is not called for this phone", repository.revokedSessions.isEmpty())
        assertEquals(listOf(AccountSecurityEffect.NavigateToLogin), effects)
    }

    @Test
    fun `a sign-out that fails on the server still leaves for the sign-in screen`() = runTest {
        coEvery { signOut() } returns Resource.Error("offline")
        val vm = loaded()
        val effects = record(vm.effect)

        vm.onRevokeSessionClick(phone)
        vm.onConfirmRevokeSession()
        advanceUntilIdle()

        coVerify { session.clearSession() }
        assertEquals(listOf(AccountSecurityEffect.NavigateToLogin), effects)
    }

    @Test
    fun `signing out every other device leaves only this one`() = runTest {
        val vm = loaded()

        vm.onRevokeOthersClick()
        vm.onConfirmRevokeOthers()
        advanceUntilIdle()

        assertEquals(1, repository.revokeOthersCalls)
        assertEquals(listOf("s-1"), vm.uiState.value.sessions.map { it.id })
    }

    // ---- Passkey ----

    @Test
    fun `renaming opens on the stored name, and an unnamed passkey opens empty`() = runTest {
        val vm = loaded()

        vm.onRenamePasskeyClick(passkey(name = "Laptop kantor"))
        assertEquals("Laptop kantor", (vm.uiState.value.dialog as SecurityDialog.RenamePasskey).name)

        vm.onRenamePasskeyClick(passkey(name = null))
        assertEquals("", (vm.uiState.value.dialog as SecurityDialog.RenamePasskey).name)
    }

    @Test
    fun `a rename is sent trimmed and the list takes the server's row`() = runTest {
        repository.passkeys = Resource.Success(listOf(passkey(id = "pk-1", name = "Lama")))
        val vm = loaded()

        vm.onRenamePasskeyClick(vm.uiState.value.passkeys!!.single())
        vm.onRenameValueChange("  HP Budi  ")
        vm.onConfirmRename()
        advanceUntilIdle()

        assertEquals(listOf("pk-1" to "HP Budi"), repository.renamed)
        assertEquals("HP Budi", vm.uiState.value.passkeys?.single()?.name)
    }

    @Test
    fun `a rename the server stored without echoing the row shows the name as sent`() = runTest {
        repository.passkeys = Resource.Success(listOf(passkey(id = "pk-1", name = "Lama")))
        repository.renameAnswer = { _, _ -> Resource.Success(null) }
        val vm = loaded()
        val effects = record(vm.effect)

        vm.onRenamePasskeyClick(vm.uiState.value.passkeys!!.single())
        vm.onRenameValueChange("HP Budi")
        vm.onConfirmRename()
        advanceUntilIdle()

        assertEquals("HP Budi", vm.uiState.value.passkeys?.single()?.name)
        assertTrue("a stored name is not an error", effects.isEmpty())
    }

    @Test
    fun `a blank name or one past fifty characters cannot be saved`() = runTest {
        val vm = loaded()
        vm.onRenamePasskeyClick(passkey())

        vm.onRenameValueChange("   ")
        assertFalse((vm.uiState.value.dialog as SecurityDialog.RenamePasskey).canSave)
        vm.onConfirmRename()

        vm.onRenameValueChange("a".repeat(51))
        assertFalse((vm.uiState.value.dialog as SecurityDialog.RenamePasskey).canSave)
        vm.onConfirmRename()
        advanceUntilIdle()

        assertTrue(repository.renamed.isEmpty())
        vm.onRenameValueChange("a".repeat(50))
        assertTrue((vm.uiState.value.dialog as SecurityDialog.RenamePasskey).canSave)
    }

    @Test
    fun `deleting the last passkey is called out before it goes`() = runTest {
        repository.passkeys = Resource.Success(listOf(passkey(id = "pk-1")))
        val vm = loaded()

        vm.onDeletePasskeyClick(vm.uiState.value.passkeys!!.single())
        assertTrue(vm.uiState.value.isLastPasskey)

        vm.onConfirmDeletePasskey()
        advanceUntilIdle()

        assertEquals(listOf("pk-1"), repository.deletedPasskeys)
        assertEquals(emptyList<Any>(), vm.uiState.value.passkeys)
        assertTrue("an empty list still shows the section, with its Add row", vm.uiState.value.showPasskeys)
    }

    // ---- the web page ----

    @Test
    fun `adding a passkey opens the school's Keamanan page, linking opens Koneksi`() = runTest {
        val vm = loaded()
        val effects = record(vm.effect)

        vm.onAddPasskeyClick()
        vm.onLinkedAccountsClick()

        assertEquals(
            listOf(
                AccountSecurityEffect.OpenWebPage("https://sman1samarinda.simsdig.id/profile/security"),
                AccountSecurityEffect.OpenWebPage("https://sman1samarinda.simsdig.id/profile/connections"),
            ),
            effects,
        )
    }

    @Test
    fun `with no school selected there is no page to open`() = runTest {
        baseUrl = null
        val vm = loaded()
        val effects = record(vm.effect)

        vm.onAddPasskeyClick()

        assertEquals(listOf(AccountSecurityEffect.ShowToast("Server sekolah belum dipilih", isError = true)), effects)
    }
}
