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

package de.gematik.ti.erp.app.prescription.detail.ui

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.CircularProgressIndicator
import androidx.compose.material.SnackbarResult
import androidx.compose.material.rememberScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import de.gematik.ti.erp.app.authentication.observer.ChooseAuthenticationNavigationEventsListener
import de.gematik.ti.erp.app.cardwall.navigation.CardWallRoutes
import de.gematik.ti.erp.app.consent.model.ConsentState
import de.gematik.ti.erp.app.consent.model.ConsentState.Companion.isConsentGranted
import de.gematik.ti.erp.app.core.LifecycleEventObserver
import de.gematik.ti.erp.app.core.LocalActivity
import de.gematik.ti.erp.app.core.R
import de.gematik.ti.erp.app.demomode.DemoModeObserver
import de.gematik.ti.erp.app.error.ErrorScreenComponent
import de.gematik.ti.erp.app.eurezept.navigation.EuRoutes
import de.gematik.ti.erp.app.invoice.model.PKVInvoiceErpModel
import de.gematik.ti.erp.app.medicationplan.navigation.MedicationPlanRoutes
import de.gematik.ti.erp.app.navigation.Screen
import de.gematik.ti.erp.app.navigation.toNavigationString
import de.gematik.ti.erp.app.pkv.consent.presentation.rememberConsentController
import de.gematik.ti.erp.app.pkv.consent.screen.ConsentScreen
import de.gematik.ti.erp.app.pkv.navigation.PkvRoutes
import de.gematik.ti.erp.app.pkv.presentation.model.InvoiceCardUiState
import de.gematik.ti.erp.app.pkv.presentation.rememberInvoiceController
import de.gematik.ti.erp.app.prescription.detail.navigation.PrescriptionDetailRoutes
import de.gematik.ti.erp.app.prescription.detail.presentation.rememberPrescriptionDetailController
import de.gematik.ti.erp.app.prescription.detail.ui.preview.PrescriptionDetailPreview
import de.gematik.ti.erp.app.prescription.detail.ui.preview.PrescriptionDetailPreviewParameter
import de.gematik.ti.erp.app.prescription.model.PrescriptionDetailBottomSheetNavigationData
import de.gematik.ti.erp.app.prescription.share.presentation.rememberSharePrescriptionController
import de.gematik.ti.erp.app.profile.model.Avatar
import de.gematik.ti.erp.app.profile.model.InsuranceType
import de.gematik.ti.erp.app.profile.model.ProfileColorNames
import de.gematik.ti.erp.app.profile.model.ProfileErpModel
import de.gematik.ti.erp.app.profile.model.ProfileImageDataErpModel
import de.gematik.ti.erp.app.profile.model.ProfileInsuranceDataErpModel
import de.gematik.ti.erp.app.redeem.navigation.RedeemRoutes
import de.gematik.ti.erp.app.userauthentication.model.UserAuthenticationErpModel
import de.gematik.ti.erp.app.utils.compose.ComposableEvent
import de.gematik.ti.erp.app.utils.compose.ErezeptAlertDialog
import de.gematik.ti.erp.app.utils.compose.LightDarkPreview
import de.gematik.ti.erp.app.utils.compose.UiStateMachine
import de.gematik.ti.erp.app.utils.compose.fullscreen.Center
import de.gematik.ti.erp.app.utils.compose.handleIntent
import de.gematik.ti.erp.app.utils.compose.preview.PreviewAppTheme
import de.gematik.ti.erp.app.utils.compose.provideEmailIntent
import de.gematik.ti.erp.app.utils.extensions.DialogScaffold
import de.gematik.ti.erp.app.utils.extensions.LocalDialog
import de.gematik.ti.erp.app.utils.extensions.LocalSnackbarScaffold
import kotlinx.coroutines.launch

class PrescriptionDetailScreen(
    override val navController: NavController,
    override val navBackStackEntry: NavBackStackEntry
) : Screen() {
    @Suppress("CyclomaticComplexMethod")
    @Composable
    override fun Content() {
        val taskId =
            navBackStackEntry.arguments?.getString(
                PrescriptionDetailRoutes.PRESCRIPTION_DETAIL_NAV_TASK_ID
            ) ?: return

        val snackbar = LocalSnackbarScaffold.current
        val dialog = LocalDialog.current
        val context = LocalContext.current
        val demoModeObserver = LocalActivity.current as? DemoModeObserver
        val isDemoMode = demoModeObserver?.isDemoMode() ?: false
        val prescriptionDetailsController = rememberPrescriptionDetailController(taskId)
        val profilePrescriptionData by prescriptionDetailsController.profilePrescription.collectAsStateWithLifecycle()
        val onClickDeletePrescriptionEvent = ComposableEvent<Unit>()
        ChooseAuthenticationNavigationEventsListener(prescriptionDetailsController, navController, dialogScaffold = dialog)
        val euRedeemFeatureFlag by prescriptionDetailsController.euRedeemFeatureFlag.collectAsStateWithLifecycle()
        val notificationsEnabled by prescriptionDetailsController.notificationsEnabled.collectAsStateWithLifecycle()
        LifecycleEventObserver { event ->
            if (event == Lifecycle.Event.ON_RESUME) prescriptionDetailsController.refreshNotificationsEnabled()
        }

        UiStateMachine(
            state = profilePrescriptionData,
            onLoading = {
                Center {
                    CircularProgressIndicator()
                }
            },
            onEmpty = {
                ErrorScreenComponent(
                    titleText = stringResource(R.string.generic_error_title),
                    bodyText = stringResource(R.string.generic_error_info),
                    tryAgainText = stringResource(R.string.cdw_fasttrack_try_again)
                )
            },
            onError = {
                ErrorScreenComponent(
                    titleText = stringResource(R.string.generic_error_title),
                    bodyText = stringResource(R.string.generic_error_info),
                    tryAgainText = stringResource(R.string.cdw_fasttrack_try_again)
                )
            },
            onContent = { (profile, prescription) ->
                // Too many controllers in one screen, consider refactoring

                val consentController = rememberConsentController()
                val invoicesController = rememberInvoiceController(profileId = profile.id)

                val activeProfileIsPkvOrBund = profile.isPkvOrBund()

                val invoice by produceState<PKVInvoiceErpModel?>(null) {
                    invoicesController.getInvoiceForTaskId(prescription.taskId).collect {
                        value = it
                    }
                }

                val consentViewState by consentController.consentViewState.collectAsStateWithLifecycle()
                val consentGranted = remember(consentViewState) { consentViewState.state.isConsentGranted() }
                val deletePrescriptionState by prescriptionDetailsController.prescriptionDeleted.collectAsStateWithLifecycle()
                val shareHandler = rememberSharePrescriptionController(profile.id)

                val mailAddress = stringResource(R.string.settings_contact_mail_address)
                val subject = stringResource(R.string.settings_feedback_mail_subject)

                rememberCoroutineScope()

                val ssoTokenValid =
                    remember(profile.userAuthentication) {
                        profile.isSSOTokenValid()
                    }

                val invoiceState = invoicesController.uiState(consentViewState.state, ssoTokenValid, invoice)

                with(prescriptionDetailsController) {
                    onBiometricAuthenticationSubmitSuccessEvent.listen {
                        navController.navigate(EuRoutes.EuConsentScreen.path(taskId))
                    }
                    onBiometricAuthenticationDeletedSuccessEvent.listen {
                        prescriptionDetailsController.deletePrescription(
                            isAuthenticationSuccess = true
                        )
                    }
                }

                LaunchedEffect(Unit) {
                    if (activeProfileIsPkvOrBund &&
                        ssoTokenValid &&
                        consentViewState.state is ConsentState.ValidState.UnknownConsent &&
                        !consentGranted
                    ) {
                        consentController.getChargeConsent(profile.id)
                    }
                }

                HandleDeletePrescriptionState(
                    state = deletePrescriptionState,
                    dialog = dialog,
                    onShowCardWall = {
                        navController.navigate(CardWallRoutes.CardWallIntroScreen.path(profile.id))
                    },
                    onConfirmDialogRequest = { (sendFeedBackMessage, errorMessage): Pair<Boolean, String>,
                            deletePrescriptionLocally: Boolean
                        ->
                        if (deletePrescriptionLocally) {
                            prescriptionDetailsController.deletePrescriptionFromLocal()
                            navController.popBackStack(
                                PrescriptionDetailRoutes.PrescriptionDetailScreen.route,
                                true
                            )
                        }
                        if (sendFeedBackMessage) {
                            context.handleIntent(
                                provideEmailIntent(
                                    address = mailAddress,
                                    body = errorMessage,
                                    subject = subject
                                )
                            )
                        }
                    },
                    onRetry = {
                        prescriptionDetailsController.deletePrescription()
                    },
                    onDismiss = {
                        prescriptionDetailsController.resetDeletePrescriptionState()
                    },
                    onBack = {
                        navController.popBackStack(
                            PrescriptionDetailRoutes.PrescriptionDetailScreen.route,
                            true
                        )
                    }
                )

                if (activeProfileIsPkvOrBund) {
                    val actionString = stringResource(R.string.consent_action_to_invoices)
                    val consentGrantedInfo = stringResource(R.string.consent_granted_info)
                    val scope = rememberCoroutineScope()
                    ConsentScreen(
                        profile = profile,
                        onShowCardWall = { navController.navigate(CardWallRoutes.CardWallIntroScreen.path(profile.id)) },
                        onConsentGranted = {
                            scope.launch {
                                val result = snackbar.showSnackbar(
                                    message = consentGrantedInfo,
                                    actionLabel = actionString
                                )
                                if (result == SnackbarResult.ActionPerformed) {
                                    navController.navigate(PkvRoutes.InvoiceListScreen.path(profile.id))
                                }
                            }
                        }
                    )
                }

                val scaffoldState = rememberScaffoldState()
                val listState = rememberLazyListState()
                val medicationSchedule by prescriptionDetailsController.medicationScheduleErpModel.collectAsStateWithLifecycle()

                DeletePrescriptionDialog(
                    dialog = dialog,
                    event = onClickDeletePrescriptionEvent,
                    hasMedicationSchedule = medicationSchedule != null,
                    hasInvoice = invoice != null
                ) {
                    prescriptionDetailsController.deletePrescription()
                }
                PrescriptionDetailScreenScaffold(
                    activeProfile = profile,
                    prescription = prescription,
                    medicationScheduleErpModel = medicationSchedule,
                    invoiceCardState = invoiceState,
                    scaffoldState = scaffoldState,
                    listState = listState,
                    isDemoMode = isDemoMode,
                    notificationsEnabled = notificationsEnabled,
                    euRedeemFeatureFlag = euRedeemFeatureFlag,
                    onClickMedication = { medication ->
                        navController.navigate(
                            PrescriptionDetailRoutes.PrescriptionDetailMedicationScreen.path(
                                taskId = taskId,
                                selectedMedication = medication.toNavigationString()
                            )
                        )
                    },
                    onGrantConsent = {
                        consentController.grantChargeConsent(profile)
                    },
                    onClickTechnicalInformation = {
                        navController.navigate(
                            PrescriptionDetailRoutes.PrescriptionDetailTechnicalInformationScreen.path(
                                taskId = prescription.taskId
                            )
                        )
                    },
                    onChangePrescriptionName = { newName ->
                        prescriptionDetailsController.updateScannedTaskName(prescription.taskId, newName)
                    },
                    onSwitchRedeemed = { redeem ->
                        prescriptionDetailsController.redeemScannedTask(prescription.taskId, redeem)
                    },
                    onClickDeletePrescription = {
                        onClickDeletePrescriptionEvent.trigger(Unit)
                    },
                    onSharePrescription = {
                        shareHandler.share(
                            taskId = prescription.taskId,
                            accessCode = prescription.accessCode,
                            name = prescription.name
                        )
                    },
                    onClickRedeemLocal = {
                        navController.navigate(
                            RedeemRoutes.RedeemLocal.path(
                                taskId = prescription.taskId
                            )
                        )
                    },
                    onClickRedeemOnline = {
                        navController.navigate(
                            RedeemRoutes.RedeemOrderOverviewScreen.path(
                                pharmacy = null,
                                orderOption = null,
                                taskId = prescription.taskId
                            )
                        )
                    },
                    onClickMedicationPlan = {
                        navController.navigate(
                            MedicationPlanRoutes.MedicationPlanScheduleDetailScreen.path(
                                taskId = taskId
                            )
                        )
                    },
                    onNavigateToRoute = { route ->
                        navController.navigate(route)
                    },
                    onShowHowLongValidBottomSheet = {
                        navController.navigate(
                            PrescriptionDetailRoutes.HowLongValidBottomSheetScreen.path(
                                taskId = prescription.taskId
                            )
                        )
                    },
                    onShowInfoBottomSheet = PrescriptionDetailBottomSheetNavigationData(
                        selPayerPrescriptionBottomSheet = {
                            navController.navigate(
                                PrescriptionDetailRoutes.SelPayerPrescriptionBottomSheetScreen.path(
                                    titleId = R.string.pres_details_exp_sel_payer_prescription,
                                    infoId = R.string.pres_details_exp_sel_payer_info
                                )
                            )
                        },
                        additionalFeeNotExemptBottomSheet = {
                            navController.navigate(
                                PrescriptionDetailRoutes.AdditionalFeeNotExemptBottomSheetScreen.path(
                                    titleId = R.string.pres_details_exp_add_fee_title,
                                    infoId = R.string.pres_details_exp_add_fee_info
                                )
                            )
                        },
                        additionalFeeExemptBottomSheet = {
                            navController.navigate(
                                PrescriptionDetailRoutes.AdditionalFeeExemptBottomSheetScreen.path(
                                    titleId = R.string.pres_details_exp_no_add_fee_title,
                                    infoId = R.string.pres_details_exp_no_add_fee_info
                                )
                            )
                        },
                        failureBottomSheet = {
                            navController.navigate(
                                PrescriptionDetailRoutes.FailureBottomSheetScreen.path(
                                    titleId = R.string.pres_details_exp_failure_title,
                                    infoId = R.string.pres_details_exp_failure_info
                                )
                            )
                        },
                        scannedPrescriptionBottomSheet = {
                            navController.navigate(
                                PrescriptionDetailRoutes.ScannedBottomSheetScreen.path(
                                    titleId = R.string.pres_details_exp_scanned_title,
                                    infoId = R.string.pres_details_exp_scanned_info
                                )
                            )
                        },
                        directAssignmentBottomSheet = {
                            navController.navigate(
                                PrescriptionDetailRoutes.DirectAssignmentBottomSheetScreen.path(
                                    titleId = R.string.pres_details_exp_da_title,
                                    infoId = R.string.pres_details_exp_da_info
                                )
                            )
                        },
                        substitutionAllowedBottomSheet = {
                            navController.navigate(
                                PrescriptionDetailRoutes.SubstitutionAllowedBottomSheetScreen.path(
                                    titleId = R.string.prescription_details_substitution_allowed,
                                    infoId = R.string.prescription_details_substitution_allowed_info
                                )
                            )
                        },
                        substitutionNotAllowedBottomSheet = {
                            navController.navigate(
                                PrescriptionDetailRoutes.SubstitutionNotAllowedBottomSheetScreen.path(
                                    titleId = R.string.prescription_details_substitution_not_allowed,
                                    infoId = R.string.prescription_details_substitution_not_allowed_info
                                )
                            )
                        },
                        emergencyFeeExemptBottomSheet = {
                            navController.navigate(
                                PrescriptionDetailRoutes.EmergencyFeeExemptBottomSheetScreen.path(
                                    titleId = R.string.pres_details_exp_em_fee_title,
                                    infoId = R.string.pres_details_exp_em_fee_info
                                )
                            )
                        },
                        emergencyFeeNotExemptBottomSheet = {
                            navController.navigate(
                                PrescriptionDetailRoutes.EmergencyFeeNotExemptBottomSheetScreen.path(
                                    titleId = R.string.pres_details_exp_no_em_fee_title,
                                    infoId = R.string.pres_details_exp_no_em_fee_info
                                )
                            )
                        },
                        teratogenicPrescriptionBottomSheet = {
                            navController.navigate(
                                PrescriptionDetailRoutes.TeratogenicPrescriptionBottomSheetScreen.path(
                                    titleId = R.string.pres_details_exp_teratogenic_bottomsheet_title,
                                    infoId = R.string.pres_details_exp_teratogenic_bottomsheet_info
                                )
                            )
                        }
                    ),
                    onClickInvoice = {
                        navController.navigate(
                            PkvRoutes.InvoiceDetailsScreen.path(
                                profileId = profile.id,
                                taskId = prescription.taskId
                            )
                        )
                    },
                    onClickRedeemInEuAbroad = {
                        if (prescriptionDetailsController.onRedeemInEuAbroadClick()) {
                            navController.navigate(EuRoutes.EuConsentScreen.path(prescription.taskId))
                        }
                    },
                    onBack = navController::popBackStack
                )
            }
        )
    }
}

@Composable
private fun DeletePrescriptionDialog(
    dialog: DialogScaffold,
    event: ComposableEvent<Unit>,
    hasMedicationSchedule: Boolean = false,
    hasInvoice: Boolean = false,
    onConfirmRequest: () -> Unit
) {
    val title = when {
        hasInvoice && hasMedicationSchedule -> stringResource(R.string.pres_detail_delete_prescription_and_plan_and_invoice_title)
        hasInvoice -> stringResource(R.string.pres_detail_delete_prescription_and_recipe)
        hasMedicationSchedule -> stringResource(R.string.pres_detail_delete_prescription_and_plan_title)
        else -> stringResource(R.string.pres_detail_delete_prescription)
    }
    val info = when {
        hasInvoice && hasMedicationSchedule -> stringResource(R.string.pres_detail_delete_prescription_and_plan_and_invoice_body)
        hasInvoice -> stringResource(R.string.pres_detail_delete_and_recipe_msg)
        hasMedicationSchedule -> stringResource(R.string.pres_detail_delete_prescription_and_plan_body)
        else -> stringResource(R.string.pres_detail_delete_msg)
    }
    event.listen {
        dialog.show { dialog ->
            ErezeptAlertDialog(
                title = title,
                bodyText = info,
                confirmText = stringResource(R.string.pres_detail_delete_yes),
                dismissText = stringResource(R.string.pres_detail_delete_no),
                onDismissRequest = {
                    dialog.dismiss()
                },
                onConfirmRequest = {
                    onConfirmRequest()
                    dialog.dismiss()
                }
            )
        }
    }
}

@LightDarkPreview
@Composable
fun PrescriptionDetailScreenPreview(
    @PreviewParameter(PrescriptionDetailPreviewParameter::class) previewData: PrescriptionDetailPreview
) {
    val listState = rememberLazyListState()
    val scaffoldState = rememberScaffoldState()
    PreviewAppTheme {
        PrescriptionDetailScreenScaffold(
            activeProfile = ProfileErpModel(
                id = "1",
                name = "Max Mustermann",
                insuranceData = ProfileInsuranceDataErpModel(
                    insurantName = "Max Mustermann",
                    insuranceIdentifier = "1234567890",
                    insuranceName = "Muster AG",
                    insuranceType = InsuranceType.GKV,
                    organizationIdentifier = null
                ),
                active = true,
                profileImageData = ProfileImageDataErpModel(
                    color = ProfileColorNames.SUN_DEW,
                    avatar = Avatar.Baby,
                    image = null
                ),
                lastAuthenticated = null,
                lastTaskSynced = null,
                lastAuditEventSynced = null,
                isConsentDrawerShown = true,
                isNewlyCreated = false,
                userAuthentication = UserAuthenticationErpModel.NotInitialized
            ),
            scaffoldState = scaffoldState,
            listState = listState,
            isDemoMode = false,
            notificationsEnabled = true,
            prescription = previewData.prescription,
            medicationScheduleErpModel = null,
            invoiceCardState = InvoiceCardUiState.NoInvoice,
            onShowInfoBottomSheet = PrescriptionDetailBottomSheetNavigationData(),
            euRedeemFeatureFlag = true,
            now = previewData.now,
            onSwitchRedeemed = {},
            onNavigateToRoute = {},
            onClickMedication = {},
            onChangePrescriptionName = {},
            onGrantConsent = {},
            onClickRedeemLocal = {},
            onClickRedeemOnline = {},
            onClickTechnicalInformation = {},
            onClickDeletePrescription = {},
            onClickMedicationPlan = {},
            onSharePrescription = {},
            onShowHowLongValidBottomSheet = {},
            onClickInvoice = {},
            onBack = {},
            onClickRedeemInEuAbroad = {}
        )
    }
}
