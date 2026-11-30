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

package de.gematik.ti.erp.app.messages.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Checkbox
import androidx.compose.material.Divider
import androidx.compose.material.Icon
import androidx.compose.material.Surface
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import de.gematik.ti.erp.app.TestTag
import de.gematik.ti.erp.app.animated.AnimationTime
import de.gematik.ti.erp.app.base.ui.RefreshWithLoginEffects
import de.gematik.ti.erp.app.communication.model.CommunicationErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationSupplyOptionTypeErpModel
import de.gematik.ti.erp.app.core.LocalApplicationInnerPadding
import de.gematik.ti.erp.app.core.LocalMainBottomBarVisibility
import de.gematik.ti.erp.app.core.R
import de.gematik.ti.erp.app.datetime.timeStateParser
import de.gematik.ti.erp.app.error.ErrorScreenComponent
import de.gematik.ti.erp.app.listitem.GemListItemDefaults
import de.gematik.ti.erp.app.material3.components.switchs.GemSwitch
import de.gematik.ti.erp.app.messages.model.InAppMessage
import de.gematik.ti.erp.app.messages.model.InAppMessageStatus
import de.gematik.ti.erp.app.messages.navigation.HandleMessageListRefresh
import de.gematik.ti.erp.app.messages.navigation.MessagesRoutes
import de.gematik.ti.erp.app.messages.presentation.CommResV3MessageListScreenState
import de.gematik.ti.erp.app.messages.presentation.archiveKey
import de.gematik.ti.erp.app.messages.presentation.rememberCommResV3MessageListController
import de.gematik.ti.erp.app.messages.ui.components.MessagesLoadingShimmer
import de.gematik.ti.erp.app.messages.ui.components.NoOrders
import de.gematik.ti.erp.app.messages.ui.components.OrderedStatusChip
import de.gematik.ti.erp.app.messages.ui.components.PickedUpStatusChip
import de.gematik.ti.erp.app.messages.ui.preview.CommResV3MessageListParameterProvider
import de.gematik.ti.erp.app.navigation.Screen
import de.gematik.ti.erp.app.padding.ApplicationInnerPadding
import de.gematik.ti.erp.app.preview.LightDarkPreview
import de.gematik.ti.erp.app.preview.PreviewTheme
import de.gematik.ti.erp.app.pulltorefresh.PullToRefresh
import de.gematik.ti.erp.app.task.model.TaskStatusEnum
import de.gematik.ti.erp.app.theme.AppTheme
import de.gematik.ti.erp.app.theme.PaddingDefaults
import de.gematik.ti.erp.app.theme.SizeDefaults
import de.gematik.ti.erp.app.utils.compose.AnimatedElevationScaffold
import de.gematik.ti.erp.app.utils.SpacerXXXLarge
import de.gematik.ti.erp.app.utils.compose.EmptyScreenComponent
import de.gematik.ti.erp.app.utils.compose.PrimaryButton
import de.gematik.ti.erp.app.utils.compose.TextButton
import de.gematik.ti.erp.app.utils.compose.animatedElevationStickySearchField
import de.gematik.ti.erp.app.utils.compose.annotatedPluralsResource
import de.gematik.ti.erp.app.utils.compose.fullscreen.Center
import de.gematik.ti.erp.app.utils.extensions.sanitizeMarkdownText
import de.gematik.ti.erp.app.utils.uistate.UiState

class CommResV3MessageListScreen(
    override val navController: NavController,
    override val navBackStackEntry: NavBackStackEntry
) : Screen() {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val messagesController = rememberCommResV3MessageListController()
        val bottomBarVisibility = LocalMainBottomBarVisibility.current
        val applicationPadding = LocalApplicationInnerPadding.current
        val listState = rememberLazyListState()
        val screenState by messagesController.screenState.collectAsStateWithLifecycle()
        val pullToRefreshState = rememberPullToRefreshState()

        LaunchedEffect(screenState.isSelectionMode) {
            bottomBarVisibility.value = !screenState.isSelectionMode
        }

        DisposableEffect(Unit) {
            onDispose {
                bottomBarVisibility.value = true
                messagesController.trackMessageCount()
            }
        }

        RefreshWithLoginEffects(
            controller = messagesController,
            pullToRefreshState = pullToRefreshState,
            navController = navController,
            navBackStackEntry = navBackStackEntry
        )

        navBackStackEntry.HandleMessageListRefresh {
            messagesController.retryFetchMessagesList()
        }

        CommResV3MessageListScreenScaffold(
            screenState = screenState,
            listState = listState,
            pullToRefreshState = pullToRefreshState,
            applicationPadding = applicationPadding,
            onClickRetry = messagesController::retryFetchMessagesList,
            onSearchValueChange = messagesController::onSearchValueChange,
            onSearchClear = messagesController::clearSearchValue,
            onHideCompletedChange = messagesController::onHideCompletedChange,
            onSelectionModeChange = messagesController::onSelectionModeChange,
            onSelectAll = messagesController::toggleAllVisibleMessages,
            onMessageCompletedChange = messagesController::toggleMessageCompleted,
            onCommitChanges = messagesController::applyArchivedStatusChanges,
            onOpenMessage = { message ->
                when (message.messageProfile) {
                    CommunicationErpModel.CommunicationProfile.InApp -> {
                        navController.navigate(MessagesRoutes.CommResV3InternalMessageDetailScreen.path())
                    }

                    CommunicationErpModel.CommunicationProfile.ErxCommunicationDispReq,
                    CommunicationErpModel.CommunicationProfile.ErxCommunicationReply -> {
                        if (message.id.isEmpty()) {
                            navController.navigate(MessagesRoutes.UnknownOrderMessageDetailScreen.path(message.taskId ?: ""))
                        } else {
                            navController.navigate(MessagesRoutes.CommResV3OrderMessageDetailScreen.path(message.id))
                        }
                    }

                    CommunicationErpModel.CommunicationProfile.EuOrder -> {
                        navController.navigate(
                            MessagesRoutes.EuRedeemMessageDetailsScreen.path(
                                orderId = message.threadOrderId,
                                threadStart = message.threadStart,
                                threadEnd = message.threadEnd,
                                pharmacyName = message.from
                            )
                        )
                    }

                    null -> Unit
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CommResV3MessageListScreenScaffold(
    screenState: CommResV3MessageListScreenState,
    listState: LazyListState,
    pullToRefreshState: PullToRefreshState,
    applicationPadding: ApplicationInnerPadding? = null,
    onClickRetry: () -> Unit,
    onSearchValueChange: (String) -> Unit,
    onSearchClear: () -> Unit,
    onHideCompletedChange: (Boolean) -> Unit,
    onSelectionModeChange: (Boolean) -> Unit,
    onSelectAll: () -> Unit,
    onMessageCompletedChange: (InAppMessage) -> Unit,
    onOpenMessage: (InAppMessage) -> Unit,
    onCommitChanges: () -> Unit
) {
    AnimatedElevationScaffold(
        topBarTitle = stringResource(R.string.messages_title),
        listState = listState,
        applicationPadding = applicationPadding.takeUnless { screenState.isSelectionMode },
        isElevationEnabled = false,
        actions = {
            if (screenState.isSelectionMode) {
                TextButton(
                    buttonText = stringResource(R.string.cancel),
                    onClick = { onSelectionModeChange(false) }
                )
            } else {
                TextButton(
                    buttonText = stringResource(R.string.invoice_header_select),
                    onClick = { onSelectionModeChange(true) },
                    enabled = screenState.hasAnyMessages
                )
            }
        },
        bottomBar = {
            if (screenState.isSelectionMode) {
                StickySelectionBottomBar(
                    modifier = Modifier.fillMaxWidth(),
                    onCommit = onCommitChanges
                )
            }
        }
    ) { innerPadding ->
        CommResV3MessageListContent(
            innerPadding = innerPadding,
            screenState = screenState,
            listState = listState,
            pullToRefreshState = pullToRefreshState,
            focusManager = LocalFocusManager.current,
            onClickRetry = onClickRetry,
            onSearchValueChange = onSearchValueChange,
            onSearchClear = onSearchClear,
            onHideCompletedChange = onHideCompletedChange,
            onSelectAll = onSelectAll,
            onMessageCompletedChange = onMessageCompletedChange,
            onOpenMessage = onOpenMessage
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CommResV3MessageListContent(
    innerPadding: PaddingValues,
    screenState: CommResV3MessageListScreenState,
    listState: LazyListState,
    pullToRefreshState: PullToRefreshState,
    focusManager: FocusManager,
    onClickRetry: () -> Unit,
    onSearchValueChange: (String) -> Unit,
    onSearchClear: () -> Unit,
    onHideCompletedChange: (Boolean) -> Unit,
    onSelectAll: () -> Unit,
    onMessageCompletedChange: (InAppMessage) -> Unit,
    onOpenMessage: (InAppMessage) -> Unit
) {
    val emptyStateDescription = stringResource(R.string.a11y_messages_empty_state)
    val loadingDescription = stringResource(R.string.a11y_messages_loading)
    val errorStateDescription = stringResource(R.string.a11y_messages_error_state)
    val searchHint = stringResource(R.string.messages_search_hint)
    val clearSearchLabel = stringResource(R.string.messages_search_clear)
    val layoutDirection = LocalLayoutDirection.current
    val bottomPadding = innerPadding.calculateBottomPadding()
    val listPadding = PaddingValues(bottom = bottomPadding + PaddingDefaults.Medium)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                start = innerPadding.calculateStartPadding(layoutDirection),
                top = innerPadding.calculateTopPadding(),
                end = innerPadding.calculateEndPadding(layoutDirection)
            )
            .consumeWindowInsets(innerPadding)
            .imePadding()
            .nestedScroll(pullToRefreshState.nestedScrollConnection)
    ) {
        // Crossfade is keyed on a coarse mode (not on the filtered list) so that typing in the search field
        // does not rebuild the list and the search field, which would drop focus and close the keyboard.
        Crossfade(
            targetState = screenState.listMode(),
            animationSpec = tween(AnimationTime.DELAY_100),
            label = "message-list-mode"
        ) { mode ->
            when (mode) {
                MessageListMode.Loading -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics {
                            contentDescription = loadingDescription
                            liveRegion = LiveRegionMode.Polite
                        }
                ) {
                    Center { MessagesLoadingShimmer() }
                }

                MessageListMode.Error -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics {
                            contentDescription = errorStateDescription
                            liveRegion = LiveRegionMode.Assertive
                        }
                ) {
                    ErrorScreenComponent(
                        titleText = stringResource(R.string.generic_error_title),
                        bodyText = stringResource(R.string.generic_error_info),
                        tryAgainText = stringResource(R.string.cdw_fasttrack_try_again),
                        onClickRetry = onClickRetry
                    )
                }

                MessageListMode.NoMessages -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics {
                            contentDescription = emptyStateDescription
                            liveRegion = LiveRegionMode.Polite
                        }
                ) {
                    Center { NoOrders { onClickRetry() } }
                }

                MessageListMode.List -> {
                    val messages = screenState.visibleMessages.data.orEmpty()
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag(TestTag.Orders.Content),
                        state = listState,
                        contentPadding = listPadding
                    ) {
                        if (screenState.isSelectionMode) {
                            item {
                                CommResV3SelectAllRow(screenState, onSelectAll)
                            }
                        } else {
                            animatedElevationStickySearchField(
                                lazyListState = listState,
                                focusManager = focusManager,
                                value = screenState.searchValue,
                                onValueChange = onSearchValueChange,
                                onRemoveValue = onSearchClear,
                                description = searchHint,
                                placeholderText = searchHint,
                                contentDescriptionText = clearSearchLabel,
                                isElevationEnabled = false
                            )
                            item {
                                CommResV3CompletedFilterRow(
                                    hideCompleted = screenState.hideCompleted,
                                    onHideCompletedChange = onHideCompletedChange
                                )
                            }
                        }
                        if (messages.isEmpty()) {
                            item { FilteredMessagesEmptyState() }
                        } else {
                            itemsIndexed(messages, key = { index, message -> "${message.archiveKey()}:$index" }) { _, message ->
                                val isCompleted = if (screenState.isSelectionMode) {
                                    message.archiveKey() in screenState.pendingCompletedMessageKeys
                                } else {
                                    message.archiveKey() in screenState.completedMessageKeys
                                }
                                CommResV3MessageListItem(
                                    message = message,
                                    isCompleted = isCompleted,
                                    isSelectionMode = screenState.isSelectionMode,
                                    onClick = {
                                        if (screenState.isSelectionMode) {
                                            onMessageCompletedChange(message)
                                        } else {
                                            onOpenMessage(message)
                                        }
                                    },
                                    onCheckedChange = { onMessageCompletedChange(message) }
                                )
                            }
                            item { SpacerXXXLarge() }
                        }
                    }
                }
            }
        }
        PullToRefresh(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = SizeDefaults.sixfoldAndQuarter),
            pullToRefreshState = pullToRefreshState
        )
    }
}

private enum class MessageListMode { Loading, Error, NoMessages, List }

private fun CommResV3MessageListScreenState.listMode(): MessageListMode = when {
    visibleMessages.isLoading -> MessageListMode.Loading
    visibleMessages.error != null -> MessageListMode.Error
    !hasAnyMessages -> MessageListMode.NoMessages
    else -> MessageListMode.List
}

@Composable
private fun StickySelectionBottomBar(
    modifier: Modifier = Modifier,
    onCommit: () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .background(AppTheme.colors.neutral000), // Ensure background is set
        color = AppTheme.colors.neutral000,
        elevation = SizeDefaults.double
    ) {
        Column(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(PaddingDefaults.Medium)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PaddingDefaults.Small)
        ) {
            PrimaryButton(
                onClick = onCommit,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = stringResource(R.string.messages_completed_label))
            }
        }
    }
}

@Composable
private fun CommResV3SelectAllRow(
    screenState: CommResV3MessageListScreenState,
    onSelectAll: () -> Unit
) {
    val messages = screenState.visibleMessages.data.orEmpty()
    val allSelected = messages.isNotEmpty() && messages.all {
        it.archiveKey() in screenState.pendingCompletedMessageKeys
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PaddingDefaults.Medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PaddingDefaults.Small)
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .toggleable(
                    value = allSelected,
                    enabled = messages.isNotEmpty(),
                    role = Role.Checkbox,
                    onValueChange = { onSelectAll() }
                )
                .padding(vertical = PaddingDefaults.Medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PaddingDefaults.Small)
        ) {
            Checkbox(
                checked = allSelected,
                enabled = messages.isNotEmpty(),
                onCheckedChange = null
            )
            Text(
                text = stringResource(R.string.messages_select_all_visible),
                style = AppTheme.typography.caption1,
                color = AppTheme.colors.neutral700
            )
        }
        Text(
            text = stringResource(R.string.messages_total_thread_count, screenState.selectedThreadCount),
            style = AppTheme.typography.caption1,
            color = AppTheme.colors.neutral700
        )
    }
}

@Composable
private fun CommResV3CompletedFilterRow(
    hideCompleted: Boolean,
    onHideCompletedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onHideCompletedChange(!hideCompleted) }
            .padding(horizontal = PaddingDefaults.Medium, vertical = PaddingDefaults.Small),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PaddingDefaults.Medium)
    ) {
        GemSwitch(
            checked = hideCompleted,
            onCheckedChange = onHideCompletedChange
        )
        Text(
            text = stringResource(R.string.messages_hide_archived),
            style = AppTheme.typography.body1,
            color = AppTheme.colors.neutral900
        )
    }
}

@Composable
private fun CommResV3MessageListItem(
    message: InAppMessage,
    isCompleted: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onCheckedChange: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        ListItem(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTag.Orders.OrderListItem)
                .then(
                    if (isSelectionMode) {
                        Modifier.toggleable(
                            value = isCompleted,
                            role = Role.Checkbox,
                            onValueChange = { onCheckedChange() }
                        )
                    } else {
                        Modifier.clickable(onClick = onClick)
                    }
                ),
            colors = GemListItemDefaults.gemListItemColors(),
            leadingContent = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(PaddingDefaults.Small),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isSelectionMode) {
                        Checkbox(
                            checked = isCompleted,
                            onCheckedChange = null
                        )
                    }
                    Image(
                        imageVector = ImageVector.vectorResource(
                            if (message.version != null || message.from == stringResource(R.string.internal_message_from)) {
                                R.drawable.message_from_team
                            } else {
                                R.drawable.message_from_pharmacie
                            }
                        ),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.widthIn(max = SizeDefaults.fourfold)
                    )
                }
            },
            overlineContent = {
                Text(
                    text = message.from,
                    style = AppTheme.typography.subtitle1,
                    color = AppTheme.colors.neutral900,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            headlineContent = {
                Text(
                    text = message.text?.sanitizeMarkdownText().orEmpty(),
                    style = AppTheme.typography.body2,
                    color = AppTheme.colors.neutral900,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            supportingContent = if (message.showsOrderStatusChip()) {
                {
                    CommResV3MessageChip(message = message, isCompleted = isCompleted)
                }
            } else {
                null
            },
            trailingContent = {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(PaddingDefaults.Small)
                ) {
                    Text(
                        text = timeStateParser(message.timeState),
                        style = AppTheme.typography.body2l,
                        color = AppTheme.colors.neutral700,
                        textAlign = TextAlign.End
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(PaddingDefaults.Tiny),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (message.isUnread) {
                            CommResV3MetaChip(
                                text = stringResource(R.string.orders_label_new),
                                backgroundColor = AppTheme.colors.primary100,
                                textColor = AppTheme.colors.primary900
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = AppTheme.colors.neutral700
                        )
                    }
                }
            }
        )
        Divider(modifier = Modifier.padding(horizontal = PaddingDefaults.Medium))
    }
}

@Composable
private fun CommResV3MessageChip(message: InAppMessage, isCompleted: Boolean) {
    if (isCompleted || message.showsOrderStatusChip()) {
        val completedText = if (isCompleted) stringResource(R.string.messages_completed_label) else null
        val optionText = if (message.showsOrderStatusChip()) {
            when (message.supplyOption) {
                CommunicationSupplyOptionTypeErpModel.DELIVERY -> stringResource(R.string.search_pharmacies_filter_delivery_service)
                CommunicationSupplyOptionTypeErpModel.SHIPMENT -> stringResource(R.string.pharmacy_order_opt_mail_two_lines)
                CommunicationSupplyOptionTypeErpModel.ON_PREMISE -> stringResource(R.string.pharmacy_order_opt_collect_two_lines)
                else -> null
            }
        } else {
            null
        }
        val prescriptionsText = if (message.prescriptionsCount > 0) {
            annotatedPluralsResource(
                R.plurals.orders_plurals_label_nr_of_prescriptions,
                message.prescriptionsCount,
                AnnotatedString(message.prescriptionsCount.toString())
            ).text
        } else {
            null
        }
        val content = listOfNotNull(completedText, optionText, prescriptionsText).joinToString(separator = " \u2022 ")

        if (isCompleted) {
            PickedUpStatusChip(content = content)
        } else {
            OrderedStatusChip(content = content)
        }
    }
}

@Composable
private fun CommResV3MessageAvatar(name: String) {
    val label = name.firstOrNull()?.uppercase().orEmpty()
    Box(
        modifier = Modifier
            .size(SizeDefaults.fourfold)
            .clip(CircleShape)
            .background(AppTheme.colors.primary100),
        contentAlignment = Alignment.Center
    ) {
        if (label.isNotEmpty()) {
            Text(
                text = label,
                style = AppTheme.typography.subtitle2,
                color = AppTheme.colors.primary700
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.ChatBubbleOutline,
                contentDescription = null,
                tint = AppTheme.colors.primary700
            )
        }
    }
}

@Composable
private fun CommResV3MetaChip(
    text: String,
    backgroundColor: androidx.compose.ui.graphics.Color,
    textColor: androidx.compose.ui.graphics.Color
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(SizeDefaults.oneHalf))
            .background(backgroundColor)
            .padding(horizontal = PaddingDefaults.Small, vertical = SizeDefaults.threeSeventyFifth),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = AppTheme.typography.caption2,
            color = textColor
        )
    }
}

private enum class CommResV3StatusChipType {
    Pending,
    Ordered,
    ReadyTomorrow,
    ReadyForPickup,
    NotAvailable,
    PickedUp
}

private fun InAppMessage.showsOrderStatusChip(): Boolean =
    prescriptionsCount > 0 &&
        messageProfile in setOf(
        CommunicationErpModel.CommunicationProfile.ErxCommunicationDispReq,
        CommunicationErpModel.CommunicationProfile.ErxCommunicationReply
    )

private fun InAppMessage.statusChipType(isCompleted: Boolean): CommResV3StatusChipType {
    if (isCompleted || taskStatus == TaskStatusEnum.Completed || orderStatus == InAppMessageStatus.PICKED_UP) {
        return CommResV3StatusChipType.PickedUp
    }

    if (orderStatus == InAppMessageStatus.READY_TOMORROW ||
        orderStatus == InAppMessageStatus.READY_FOR_PICKUP ||
        orderStatus == InAppMessageStatus.NOT_AVAILABLE
    ) {
        return when (orderStatus) {
            InAppMessageStatus.NOT_AVAILABLE -> CommResV3StatusChipType.NotAvailable
            InAppMessageStatus.READY_TOMORROW -> CommResV3StatusChipType.ReadyTomorrow
            InAppMessageStatus.READY_FOR_PICKUP -> CommResV3StatusChipType.ReadyForPickup
            else -> CommResV3StatusChipType.Pending
        }
    }

    val content = lastMessage?.lastMessageDetails?.content.orEmpty()
    if (content.contains("unknown", ignoreCase = true) ||
        content.contains("abholinfo=unknown", ignoreCase = true)
    ) {
        return CommResV3StatusChipType.Pending
    }
    return when (orderStatus) {
        InAppMessageStatus.NOT_AVAILABLE -> CommResV3StatusChipType.NotAvailable
        InAppMessageStatus.READY_TOMORROW -> CommResV3StatusChipType.ReadyTomorrow
        InAppMessageStatus.READY_FOR_PICKUP -> CommResV3StatusChipType.ReadyForPickup
        InAppMessageStatus.PENDING -> CommResV3StatusChipType.Pending
        InAppMessageStatus.ORDERED -> CommResV3StatusChipType.Ordered
        InAppMessageStatus.PICKED_UP, null -> CommResV3StatusChipType.Ordered
    }
}

@Suppress("UnusedPrivateMember")
@Composable
private fun InAppMessage.orderStatusLabel(isCompleted: Boolean): String = when (statusChipType(isCompleted)) {
    CommResV3StatusChipType.Pending -> when (supplyOption) {
        CommunicationSupplyOptionTypeErpModel.DELIVERY,
        CommunicationSupplyOptionTypeErpModel.SHIPMENT -> stringResource(R.string.message_card_delivery_status_preparing)

        else -> stringResource(R.string.prescription_status_in_progress)
    }

    CommResV3StatusChipType.Ordered -> stringResource(R.string.prescription_status_ordered)
    CommResV3StatusChipType.ReadyTomorrow -> stringResource(R.string.messages_status_ready_tomorrow)
    CommResV3StatusChipType.ReadyForPickup -> when (supplyOption) {
        CommunicationSupplyOptionTypeErpModel.DELIVERY -> stringResource(R.string.prescription_status_on_the_way)
        CommunicationSupplyOptionTypeErpModel.SHIPMENT -> stringResource(R.string.prescription_status_shipped)
        else -> stringResource(R.string.prescription_status_ready_for_pickup)
    }

    CommResV3StatusChipType.NotAvailable -> when (supplyOption) {
        CommunicationSupplyOptionTypeErpModel.DELIVERY,
        CommunicationSupplyOptionTypeErpModel.SHIPMENT -> stringResource(R.string.prescription_status_delivery_delayed)

        else -> stringResource(R.string.prescription_status_not_deliverable)
    }

    CommResV3StatusChipType.PickedUp -> when (supplyOption) {
        CommunicationSupplyOptionTypeErpModel.DELIVERY,
        CommunicationSupplyOptionTypeErpModel.SHIPMENT -> stringResource(R.string.prescription_status_delivered)

        else -> stringResource(R.string.messages_status_picked_up)
    }
}

@Composable
private fun FilteredMessagesEmptyState() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = SizeDefaults.sixfold),
        contentAlignment = Alignment.Center
    ) {
        EmptyScreenComponent(
            title = stringResource(R.string.messages_filtered_empty_title),
            body = stringResource(R.string.messages_filtered_empty_subtitle),
            image = {},
            button = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@LightDarkPreview
@Composable
fun CommResV3MessageListScreenPreview(
    @PreviewParameter(CommResV3MessageListParameterProvider::class)
    ordersData: UiState<List<InAppMessage>>,
    isCompleted: (InAppMessage) -> Boolean = { false }
) {
    PreviewTheme {
        val completedMessageKeys = ordersData.data.orEmpty().filter(isCompleted).map { it.archiveKey() }.toSet()
        CommResV3MessageListScreenScaffold(
            screenState = CommResV3MessageListScreenState(
                visibleMessages = ordersData,
                totalThreadCount = ordersData.data.orEmpty().size,
                completedMessageKeys = completedMessageKeys,
                hideCompleted = completedMessageKeys.isEmpty()
            ),
            listState = rememberLazyListState(),
            pullToRefreshState = rememberPullToRefreshState(),
            onClickRetry = {},
            onSearchValueChange = {},
            onSearchClear = {},
            onHideCompletedChange = {},
            onSelectionModeChange = {},
            onSelectAll = {},
            onMessageCompletedChange = {},
            onOpenMessage = {},
            onCommitChanges = {}
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@LightDarkPreview
@Composable
fun CommResV3MessageListSelectionPreview(
    @PreviewParameter(CommResV3MessageListParameterProvider::class)
    ordersData: UiState<List<InAppMessage>>
) {
    PreviewTheme {
        val firstKey = ordersData.data?.firstOrNull()?.archiveKey().orEmpty()
        CommResV3MessageListScreenScaffold(
            screenState = CommResV3MessageListScreenState(
                visibleMessages = ordersData,
                totalThreadCount = ordersData.data.orEmpty().size,
                isSelectionMode = true,
                pendingCompletedMessageKeys = setOf(firstKey)
            ),
            listState = rememberLazyListState(),
            pullToRefreshState = rememberPullToRefreshState(),
            onClickRetry = {},
            onSearchValueChange = {},
            onSearchClear = {},
            onHideCompletedChange = {},
            onSelectionModeChange = {},
            onSelectAll = {},
            onMessageCompletedChange = {},
            onOpenMessage = {},
            onCommitChanges = {}
        )
    }
}
