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

package de.gematik.ti.erp.app.messages.ui.components

import de.gematik.ti.erp.app.messages.presentation.rememberMessageBottomSheetController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import de.gematik.ti.erp.app.TestTag
import de.gematik.ti.erp.app.core.ClipBoardCopy
import de.gematik.ti.erp.app.core.R
import de.gematik.ti.erp.app.datetime.rememberErpTimeFormatter
import de.gematik.ti.erp.app.error.ErrorScreenComponent
import de.gematik.ti.erp.app.messages.domain.model.OrderUseCaseData
import de.gematik.ti.erp.app.messages.navigation.MessagesRoutesBackStackEntryArguments
import de.gematik.ti.erp.app.messages.ui.preview.MessageSheetsPreviewData
import de.gematik.ti.erp.app.messages.ui.preview.MessagesPreviewParameterProvider
import de.gematik.ti.erp.app.navigation.BottomSheetScreen
import de.gematik.ti.erp.app.preview.LightDarkPreview
import de.gematik.ti.erp.app.preview.PreviewTheme
import de.gematik.ti.erp.app.theme.AppTheme
import de.gematik.ti.erp.app.theme.PaddingDefaults
import de.gematik.ti.erp.app.theme.SizeDefaults
import de.gematik.ti.erp.app.utils.SpacerLarge
import de.gematik.ti.erp.app.utils.SpacerMedium
import de.gematik.ti.erp.app.utils.SpacerSmall
import de.gematik.ti.erp.app.utils.compose.ClickableAnnotatedText
import de.gematik.ti.erp.app.utils.compose.PrimaryButtonSmall
import de.gematik.ti.erp.app.utils.compose.createBitMatrix
import de.gematik.ti.erp.app.utils.compose.createPhoneNumberAnnotations
import de.gematik.ti.erp.app.utils.compose.drawDataMatrix
import de.gematik.ti.erp.app.utils.extensions.openUriWhenValid
import de.gematik.ti.erp.app.utils.isNotNullOrEmpty
import de.gematik.ti.erp.app.utils.letNotNull
import de.gematik.ti.erp.app.utils.letNotNullOnCondition

// TODO CommResV3 design: https://www.figma.com/design/Xg4X8ULc7fwxzkxaCnxW0I/%F0%9F%A4%96-eRezept-Android?node-id=41291-19441&m=dev
// Not Part of MVP

class MessageBottomSheetScreen(
    override val navController: NavController,
    override val navBackStackEntry: NavBackStackEntry
) : BottomSheetScreen(forceToMaxHeight = true, withCloseButton = true) {
    @Composable
    override fun Content() {
        val arguments = MessagesRoutesBackStackEntryArguments(navBackStackEntry)
        val controller = rememberMessageBottomSheetController(
            communicationId = arguments.communicationId,
            orderId = arguments.orderIdOrNull,
            taskId = arguments.taskIdOrNull
        )
        val state by controller.content.collectAsStateWithLifecycle()

        when {
            state.isLoading -> Unit
            state.data != null -> MessageBottomSheetScreenContent(
                order = state.data?.order,
                message = state.data?.message
            )

            else -> ErrorScreenComponent(
                titleText = stringResource(R.string.generic_error_title),
                bodyText = stringResource(R.string.generic_error_info),
                tryAgainText = stringResource(R.string.cdw_fasttrack_try_again),
                onClickRetry = controller::load
            )
        }
    }
}

@Composable
fun MessageBottomSheetScreenContent(
    order: OrderUseCaseData.OrderDetail?,
    message: OrderUseCaseData.Message?
) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = PaddingDefaults.Medium)
            .padding(bottom = PaddingDefaults.Large)
            .navigationBarsPadding()
    ) {
        SpacerMedium()
        if (order == null && message == null) {
            ErrorScreenComponent(
                titleText = stringResource(R.string.generic_error_title),
                bodyText = stringResource(R.string.generic_error_info),
                tryAgainText = stringResource(R.string.cdw_fasttrack_try_again),
                noMaxSize = true
            )
        }

        letNotNull(order, message) { order, message ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .testTag(TestTag.Orders.Messages.Content)
            ) {
                when (message.type) {
                    OrderUseCaseData.Message.Type.All -> AllSheetContent(message)
                    OrderUseCaseData.Message.Type.Link -> LinkSheetContent(message)
                    OrderUseCaseData.Message.Type.PickUpCodeDMC,
                    OrderUseCaseData.Message.Type.PickUpCodeHR
                    -> CodeSheetContent(message)

                    OrderUseCaseData.Message.Type.Text -> TextSheetContent(message)
                    OrderUseCaseData.Message.Type.Empty -> EmptySheetContent(order.pharmacy.pharmacyName())
                }
            }
        }
    }
}

@Composable
private fun AllSheetContent(
    message: OrderUseCaseData.Message
) {
    Column(verticalArrangement = Arrangement.spacedBy(PaddingDefaults.Large)) {
        CodeSheetContent(message)
        message.content?.let { TextSheetContent(message) }
        message.link?.let { LinkSheetContent(message) }
    }
}

@Composable
fun LinkSheetContent(
    message: OrderUseCaseData.Message
) {
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTag.Orders.Messages.Link),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (message.type != OrderUseCaseData.Message.Type.All) {
            Text(
                stringResource(R.string.open_link),
                style = AppTheme.typography.subtitle1,
                textAlign = TextAlign.Center
            )
            SpacerSmall()
            Text(
                stringResource(R.string.orders_link_info),
                style = AppTheme.typography.body2l,
                textAlign = TextAlign.Center
            )
            message.link?.takeIf { it.isNotBlank() }?.let { link ->
                SpacerSmall()
                Text(
                    text = link,
                    style = AppTheme.typography.body2,
                    color = AppTheme.colors.primary700,
                    textAlign = TextAlign.Center
                )
            }
            SpacerLarge()
        }
        PrimaryButtonSmall(
            modifier = Modifier.testTag(TestTag.Orders.Messages.LinkButton),
            onClick = {
                message.link?.let { uriHandler.openUriWhenValid(it) }
            }
        ) {
            Text(stringResource(R.string.open_link))
        }
    }
}

@Deprecated("Kept for future clarification between Warenkorb and Link bottom sheet")
@Composable
fun CartSheetContent(
    message: OrderUseCaseData.Message
) {
    val uriHandler = LocalUriHandler.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestTag.Orders.Messages.Link),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (message.type != OrderUseCaseData.Message.Type.All) {
            Text(
                stringResource(R.string.orders_cart_ready),
                style = AppTheme.typography.subtitle1,
                textAlign = TextAlign.Center
            )
            SpacerSmall()
            Text(
                stringResource(R.string.orders_cart_ready_info),
                style = AppTheme.typography.body2l,
                textAlign = TextAlign.Center
            )
            SpacerLarge()
        }
        PrimaryButtonSmall(
            modifier = Modifier.testTag(TestTag.Orders.Messages.LinkButton),
            onClick = {
                message.link?.let { uriHandler.openUriWhenValid(it) }
            }
        ) {
            Text(stringResource(R.string.orders_open_cart_link))
        }
    }
}

@Composable
fun TextSheetContent(
    message: OrderUseCaseData.Message,
    modifier: Modifier = Modifier
) {
    val hapticFeedback = LocalHapticFeedback.current
    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics(true) { testTag = TestTag.Orders.Messages.Text }
    ) {
        val messageText = message.content ?: ""

        ClickableAnnotatedText(
            text = createPhoneNumberAnnotations(
                text = messageText,
                textColor = AppTheme.colors.neutral700,
                phoneNumberColor = AppTheme.colors.primary700
            ),
            style = AppTheme.typography.body2,
            onClick = { annotation ->
                val intent = Intent(Intent.ACTION_DIAL).apply {
                    data = Uri.parse("tel:${annotation.item}")
                }
                context.startActivity(intent)
            },
            onLongPress = {
                ClipBoardCopy.copyToClipboardWithHaptic(
                    context = context,
                    text = messageText,
                    label = "",
                    hapticFeedback = hapticFeedback
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    color = AppTheme.colors.neutral100,
                    shape = RoundedCornerShape(PaddingDefaults.Medium)
                )
                .padding(PaddingDefaults.Medium)
        )

        SpacerSmall()

        val formatter = rememberErpTimeFormatter()
        val sentOnString = remember { // do we need to remember???
            formatter.timestamp(message.sentOn)
        }

        Text(
            sentOnString,
            style = AppTheme.typography.caption1l,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.End)
        )
    }
}

@Composable
fun CodeSheetContent(
    message: OrderUseCaseData.Message
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        letNotNullOnCondition(
            first = message.pickUpCodeDMC,
            condition = { message.pickUpCodeDMC?.isNotBlank() == true }
        ) { code ->
            DataMatrixCode(payload = code, modifier = Modifier.size(SizeDefaults.eighteenfold))
            SpacerMedium()
        }

        letNotNullOnCondition(
            first = message.pickUpCodeHR,
            condition = { message.pickUpCodeHR?.isNotBlank() == true }
        ) { code ->
            CodeLabel(code = code)
            SpacerSmall()
        }

        if (message.pickUpCodeHR.isNotNullOrEmpty() || message.pickUpCodeDMC.isNotNullOrEmpty()) {
            OrdersCodeInfo()
        }
    }
}

@Composable
fun OrdersCodeInfo() {
    Text(
        stringResource(R.string.orders_code_title),
        style = AppTheme.typography.subtitle1,
        textAlign = TextAlign.Center
    )
    SpacerSmall()
    Text(
        stringResource(R.string.orders_code_info),
        style = AppTheme.typography.body2l,
        textAlign = TextAlign.Center
    )
}

@Composable
private fun CodeLabel(
    code: String
) {
    Box(
        Modifier
            .background(AppTheme.colors.neutral100, RoundedCornerShape(SizeDefaults.one))
            .padding(horizontal = PaddingDefaults.ShortMedium, vertical = PaddingDefaults.ShortMedium / 2)
            .semantics(true) { testTag = TestTag.Orders.Messages.CodeLabelContent }
    ) {
        Text(
            code,
            style = AppTheme.typography.subtitle2l,
            textAlign = TextAlign.Center,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1
        )
    }
}

@Composable
fun EmptySheetContent(pharmacyName: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .testTag(TestTag.Orders.Messages.Empty),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            stringResource(R.string.orders_no_message_title),
            style = AppTheme.typography.subtitle1,
            textAlign = TextAlign.Center
        )
        SpacerSmall()
        Text(
            stringResource(R.string.orders_no_message, pharmacyName),
            style = AppTheme.typography.body2l,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DataMatrixCode(payload: String, modifier: Modifier) {
    val matrix = remember(payload) { createBitMatrix(payload) }

    Box(
        modifier = Modifier
            .then(modifier)
            .background(Color.White)
            .padding(PaddingDefaults.Small)
            .testTag(TestTag.Orders.Messages.Code)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawDataMatrix(matrix)
        )
    }
}

@Composable
fun OrderUseCaseData.Pharmacy.pharmacyName() =
    name.ifBlank {
        stringResource(R.string.orders_generic_pharmacy_name)
    }

@LightDarkPreview
@Composable
fun MessageBottomSheetScreenContentNoOrderEmptyPreview() {
    PreviewTheme {
        MessageBottomSheetScreenContent(
            order = null,
            message = null
        )
    }
}

@LightDarkPreview
@Composable
fun MessageBottomSheetScreenContentPreview(
    @PreviewParameter(MessagesPreviewParameterProvider::class) message: OrderUseCaseData.Message?
) {
    PreviewTheme {
        MessageBottomSheetScreenContent(
            order = MessageSheetsPreviewData.ORDER_DETAIL_PREVIEW,
            message = message
        )
    }
}

@LightDarkPreview
@Composable
fun MessageBottomSheetScreenPickUpCodeContentPreview() {
    PreviewTheme {
        MessageBottomSheetScreenContent(
            order = MessageSheetsPreviewData.ORDER_DETAIL_PREVIEW,
            message = MessageSheetsPreviewData.PICK_DMC_HR_CODE_MESSAGE_PREVIEW
        )
    }
}

@LightDarkPreview
@Composable
fun MessageBottomSheetScreenLinkContentPreview() {
    PreviewTheme {
        MessageBottomSheetScreenContent(
            order = MessageSheetsPreviewData.ORDER_DETAIL_PREVIEW,
            message = MessageSheetsPreviewData.MESSAGE_WITH_URL_PREVIEW
        )
    }
}

@Suppress("DEPRECATION")
@LightDarkPreview
@Composable
fun MessageBottomSheetScreenCartContentPreview() {
    PreviewTheme {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = PaddingDefaults.Medium)
                .padding(bottom = PaddingDefaults.Large)
        ) {
            SpacerMedium()
            CartSheetContent(
                message = MessageSheetsPreviewData.MESSAGE_WITH_URL_PREVIEW
            )
        }
    }
}
