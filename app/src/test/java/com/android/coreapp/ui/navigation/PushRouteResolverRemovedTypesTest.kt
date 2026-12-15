package com.android.coreapp.ui.navigation

import com.android.core.notification.domain.model.PushMessage
import com.android.core.notification.domain.model.PushNotificationType
import com.android.feature.cbt.domain.usecase.GetMyExamsUseCase
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/** The disposition and outgoing letter notices Notifikasi still shows: a tap only marks them read. */
@RunWith(Parameterized::class)
class PushRouteResolverRemovedTypesTest(private val type: PushNotificationType) {

    private val resolver = PushRouteResolver(mockk<GetMyExamsUseCase>())

    @Test
    fun `a tap has nowhere to go`() = runTest {
        assertNull(type.name, resolver.resolve(message(type, "entity-9")))
    }

    private fun message(type: PushNotificationType, entityId: String) = PushMessage(
        notificationId = "notif-1",
        type = type,
        entityId = entityId,
        title = "",
        body = "",
    )

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun types() = listOf(
            PushNotificationType.DISPOSITION_RECEIVED,
            PushNotificationType.DISPOSITION_REASSIGNED,
            PushNotificationType.DISPOSITION_DEADLINE_CHANGED,
            PushNotificationType.DISPOSITION_OVERDUE,
            PushNotificationType.DISPOSITION_REPLY_REQUESTED,
            PushNotificationType.DISPOSITION_REPLY_REMINDER,
            PushNotificationType.DISPOSITION_COMMENTED,
            PushNotificationType.OUTGOING_LETTER_REVIEW_REQUESTED,
            PushNotificationType.OUTGOING_LETTER_RETURNED,
            PushNotificationType.OUTGOING_LETTER_APPROVAL_REQUESTED,
            PushNotificationType.OUTGOING_LETTER_APPROVED,
            PushNotificationType.OUTGOING_LETTER_REJECTED,
            PushNotificationType.OUTGOING_LETTER_COMPLETED,
            PushNotificationType.OUTGOING_LETTER_CANCELLED,
        )
    }
}
