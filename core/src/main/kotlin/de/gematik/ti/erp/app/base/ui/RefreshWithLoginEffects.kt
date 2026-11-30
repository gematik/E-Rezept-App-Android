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

package de.gematik.ti.erp.app.base.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import de.gematik.ti.erp.app.authentication.observer.ChooseAuthenticationNavigationEventsListener
import de.gematik.ti.erp.app.core.LocalIntentHandler
import de.gematik.ti.erp.app.base.presentation.RefreshResourcesController
import de.gematik.ti.erp.app.pulltorefresh.PullToRefresh
import de.gematik.ti.erp.app.pulltorefresh.extensions.trigger
import de.gematik.ti.erp.app.pulltorefresh.extensions.triggerEnd
import de.gematik.ti.erp.app.pulltorefresh.extensions.triggerStart
import de.gematik.ti.erp.app.theme.SizeDefaults
import de.gematik.ti.erp.app.utils.extensions.LocalDialog
import kotlinx.coroutines.flow.collectLatest

private const val LOGIN_STARTED_FOR_REFRESH = "LOGIN_STARTED_FOR_REFRESH"

/**
 * Connects the screen [controller] with the pull to refresh of its screen:
 * pulling downloads everything for the active profile, or starts the login if the user is not logged in.
 * When the user comes back from the login to this screen ([navBackStackEntry]), everything is downloaded.
 *
 * @param onPullToRefresh what a pull does, by default [RefreshResourcesController.refresh]; a screen can check
 * something first, e.g. the consent of a PKV profile
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefreshWithLoginEffects(
    controller: RefreshResourcesController,
    pullToRefreshState: PullToRefreshState,
    navController: NavController,
    navBackStackEntry: NavBackStackEntry,
    onPullToRefresh: () -> Unit = controller::refresh
) {
    ChooseAuthenticationNavigationEventsListener(
        controller = controller,
        navController = navController,
        dialogScaffold = LocalDialog.current
    )

    // The indicator is also shown by the controller (download, biometric login). Showing it starts the pull trigger
    // too, which must not refresh again: during the biometric login the token is not saved yet, so a second login
    // (fingerprint prompt) would be started.
    var isShownByController by remember { mutableStateOf(false) }
    controller.refreshEvent.listen { isRefreshing ->
        if (isRefreshing) {
            if (!pullToRefreshState.isRefreshing) {
                isShownByController = true
                pullToRefreshState.triggerStart()
            }
        } else {
            isShownByController = false
            pullToRefreshState.triggerEnd()
        }
    }
    controller.loginStartedEvent.listen { started ->
        navBackStackEntry.savedStateHandle[LOGIN_STARTED_FOR_REFRESH] = started
    }

    pullToRefreshState.trigger(block = { if (!isShownByController) onPullToRefresh() })

    val savedStateHandle = navBackStackEntry.savedStateHandle
    val isLoginPending = { savedStateHandle.get<Boolean>(LOGIN_STARTED_FOR_REFRESH) == true }
    val refreshAfterLogin: suspend () -> Unit = {
        if (isLoginPending() && controller.refreshIfLoggedIn()) {
            savedStateHandle.remove<Boolean>(LOGIN_STARTED_FOR_REFRESH)
        }
    }

    // back from the card wall; the flag stays until the user is logged in, e.g. for a gID login that finishes later
    LaunchedEffect(navBackStackEntry) { refreshAfterLogin() }

    // back from the login with an external app (gID); the flow replays the last login, so only a pending one counts
    val intentHandler = LocalIntentHandler.current
    LaunchedEffect(Unit) {
        intentHandler.gidSuccessfulIntent.collectLatest { refreshAfterLogin() }
    }
}

/** Lets [content] be pulled down to refresh and shows the indicator below the top bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RefreshResourcesBox(
    pullToRefreshState: PullToRefreshState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(pullToRefreshState.nestedScrollConnection)
    ) {
        content()
        PullToRefresh(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = SizeDefaults.sixfoldAndQuarter),
            pullToRefreshState = pullToRefreshState
        )
    }
}
