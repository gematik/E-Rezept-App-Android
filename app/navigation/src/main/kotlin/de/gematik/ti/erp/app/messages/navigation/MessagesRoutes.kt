/*
 * Copyright (Change Date see Readme), gematik GmbH
 *
 * Licensed under the EUPL, Version 1.2 or - as soon they will be approved by the
 * European Commission – subsequent versions of the EUPL (the "Licence").
 * You may not use this work except in compliance with the Licence.
 *
 * You find a copy of the Licence in the "Licence" file or at
 * https://joinup.ec.europa.eu/collection/eupl/eupl-text-eupl-12
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the Licence is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either expressed or implied.
 * In case of changes by gematik GmbH find details in the "Readme" file.
 *
 * See the Licence for the specific language governing permissions and limitations under the Licence.
 *
 * *******
 *
 * For additional notes and disclaimer from gematik and in case of changes by gematik find details in the "Readme" file.
 */

package de.gematik.ti.erp.app.messages.navigation

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.navArgument
import de.gematik.ti.erp.app.navigation.NavigationRouteNames
import de.gematik.ti.erp.app.navigation.NavigationRoutes
import de.gematik.ti.erp.app.navigation.Routes
import kotlinx.datetime.Instant

object MessagesRoutes : NavigationRoutes {
    override fun subGraphName() = "messages"
    const val MESSAGE_NAV_ORDER_ID = "MESSAGE_NAV_ORDER_ID"
    const val MESSAGE_NAV_TASK_ID = "MESSAGE_NAV_TASK_ID"
    const val MESSAGE_NAV_COMMUNICATION_ID = "MESSAGE_NAV_COMMUNICATION_ID"
    const val MESSAGE_NAV_THREAD_START = "MESSAGE_NAV_THREAD_START"
    const val MESSAGE_NAV_THREAD_END = "MESSAGE_NAV_THREAD_END"
    const val MESSAGE_NAV_DETAIL_TITLE = "MESSAGE_NAV_DETAIL_TITLE"
    const val MESSAGE_LIST_NEEDS_REFRESH = "MESSAGE_LIST_NEEDS_REFRESH"

    object MessageListScreen : Routes(NavigationRouteNames.MessageListScreen.name)

    object CommResV3MessageListScreen : Routes(NavigationRouteNames.CommResV3MessageListScreen.name)

    object OrderMessageDetailScreen : Routes(
        NavigationRouteNames.OrderMessageDetailScreen.name,
        navArgument(MESSAGE_NAV_ORDER_ID) { type = NavType.StringType }
    ) {
        fun path(orderId: String) =
            path(
                MESSAGE_NAV_ORDER_ID to orderId
            )
    }

    object CommResV3OrderMessageDetailScreen : Routes(
        NavigationRouteNames.CommResV3OrderMessageDetailScreen.name,
        navArgument(MESSAGE_NAV_ORDER_ID) { type = NavType.StringType }
    ) {
        fun path(orderId: String) =
            path(
                MESSAGE_NAV_ORDER_ID to orderId
            )
    }

    object UnknownOrderMessageDetailScreen : Routes(
        NavigationRouteNames.UnknownOrderMessageDetailScreen.name,
        navArgument(MESSAGE_NAV_TASK_ID) { type = NavType.StringType }
    ) {
        fun path(taskId: String) =
            path(
                MESSAGE_NAV_TASK_ID to taskId
            )
    }

    /**
     * Only identifiers go into the route, the sheet loads the message itself. An order with hundreds of
     * communications would otherwise end up serialised in the route, which freezes and finally crashes the app.
     * Either [orderId] or, for a reply without an order, [taskId] tells where to look for the message.
     */
    object MessageBottomSheetScreen : Routes(
        NavigationRouteNames.MessageBottomSheetScreen.name,
        navArgument(MESSAGE_NAV_COMMUNICATION_ID) { type = NavType.StringType },
        navArgument(MESSAGE_NAV_ORDER_ID) {
            type = NavType.StringType
            nullable = true
        },
        navArgument(MESSAGE_NAV_TASK_ID) {
            type = NavType.StringType
            nullable = true
        }
    ) {
        fun path(communicationId: String, orderId: String? = null, taskId: String? = null) =
            path(
                MESSAGE_NAV_COMMUNICATION_ID to communicationId,
                MESSAGE_NAV_ORDER_ID to orderId?.takeIf { it.isNotEmpty() },
                MESSAGE_NAV_TASK_ID to taskId?.takeIf { it.isNotEmpty() }
            )
    }

    object EuRedeemMessageDetailsScreen : Routes(
        NavigationRouteNames.EuRedeemMessageDetailsScreen.name,
        navArgument(MESSAGE_NAV_ORDER_ID) { type = NavType.StringType },
        navArgument(MESSAGE_NAV_THREAD_START) { type = NavType.LongType },
        navArgument(MESSAGE_NAV_THREAD_END) { type = NavType.LongType },
        navArgument(MESSAGE_NAV_DETAIL_TITLE) { type = NavType.StringType }
    ) {
        fun path(
            orderId: String?,
            threadStart: Instant?,
            threadEnd: Instant?,
            pharmacyName: String?
        ) = path(
            MESSAGE_NAV_ORDER_ID to orderId,
            MESSAGE_NAV_THREAD_START to threadStart?.toEpochMilliseconds(),
            MESSAGE_NAV_THREAD_END to threadEnd?.toEpochMilliseconds(),
            MESSAGE_NAV_DETAIL_TITLE to pharmacyName
        )
    }

    object InternalMessageDetailScreen : Routes(
        NavigationRouteNames.InternalMessageDetailScreen.name
    )

    object CommResV3InternalMessageDetailScreen : Routes(
        NavigationRouteNames.CommResV3InternalMessageDetailScreen.name
    )
}

data class MessagesRoutesBackStackEntryArguments(
    private val navBackStackEntry: NavBackStackEntry
) {
    val orderId
        get() = requireNotNull(navBackStackEntry.arguments?.getString(MessagesRoutes.MESSAGE_NAV_ORDER_ID))

    val taskId
        get() = requireNotNull(navBackStackEntry.arguments?.getString(MessagesRoutes.MESSAGE_NAV_TASK_ID))

    val threadStart
        get() = requireNotNull(navBackStackEntry.arguments?.getLong(MessagesRoutes.MESSAGE_NAV_THREAD_START)?.let { Instant.fromEpochMilliseconds(it) })

    val threadEnd
        get() = requireNotNull(navBackStackEntry.arguments?.getLong(MessagesRoutes.MESSAGE_NAV_THREAD_END)?.let { Instant.fromEpochMilliseconds(it) })

    val euPharmacyName
        get() = navBackStackEntry.arguments?.getString(MessagesRoutes.MESSAGE_NAV_DETAIL_TITLE)

    val communicationId
        get() = requireNotNull(navBackStackEntry.arguments?.getString(MessagesRoutes.MESSAGE_NAV_COMMUNICATION_ID))

    val orderIdOrNull
        get() = navBackStackEntry.arguments?.getString(MessagesRoutes.MESSAGE_NAV_ORDER_ID)

    val taskIdOrNull
        get() = navBackStackEntry.arguments?.getString(MessagesRoutes.MESSAGE_NAV_TASK_ID)
}
