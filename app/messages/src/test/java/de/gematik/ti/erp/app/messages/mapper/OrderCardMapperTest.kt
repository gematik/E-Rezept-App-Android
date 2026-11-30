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

package de.gematik.ti.erp.app.messages.mapper

import de.gematik.ti.erp.app.communication.model.payload.CommunicationReplyLinkPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationReplyPayloadV1ErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationReplyPickupCodeDMCPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationReplyPickupCodeHRPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationReplyTextPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationSupplyOptionTypeErpModel
import de.gematik.ti.erp.app.communication.model.payload.CommunicationTypeErpModel
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestCommunicationPayloadV1ErpModel
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestCommunicationPayloadV3ErpModel
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestDeliveryPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestReservationPayloadErpModel
import de.gematik.ti.erp.app.communication.model.payload.DispenseRequestShipmentPayloadErpModel
import de.gematik.ti.erp.app.messages.domain.model.OrderUseCaseData
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.test.assertIs

class OrderCardMapperTest {

    @Test
    fun `dispenseSupplyOption resolves correctly for all payload models`() {
        val v1 = DispenseRequestCommunicationPayloadV1ErpModel(
            supplyOptionsType = CommunicationSupplyOptionTypeErpModel.DELIVERY
        )
        val v3 = DispenseRequestCommunicationPayloadV3ErpModel(
            supplyOptionsType = CommunicationSupplyOptionTypeErpModel.SHIPMENT
        )
        val reservation = DispenseRequestReservationPayloadErpModel(
            supplyOptionsType = CommunicationSupplyOptionTypeErpModel.ON_PREMISE
        )
        val delivery = DispenseRequestDeliveryPayloadErpModel()
        val shipment = DispenseRequestShipmentPayloadErpModel()

        assertEquals(CommunicationSupplyOptionTypeErpModel.DELIVERY, v1.dispenseSupplyOption())
        assertEquals(CommunicationSupplyOptionTypeErpModel.SHIPMENT, v3.dispenseSupplyOption())
        assertEquals(CommunicationSupplyOptionTypeErpModel.ON_PREMISE, reservation.dispenseSupplyOption())
        assertEquals(CommunicationSupplyOptionTypeErpModel.DELIVERY, delivery.dispenseSupplyOption())
        assertEquals(CommunicationSupplyOptionTypeErpModel.SHIPMENT, shipment.dispenseSupplyOption())
        assertEquals(CommunicationSupplyOptionTypeErpModel.UNKNOWN, null.dispenseSupplyOption())
    }

    @Test
    fun `dispenseDeliveryAddress joins the address fields into one line`() {
        val v1 = DispenseRequestCommunicationPayloadV1ErpModel(
            address = listOf("Hauptstr. 1", " ", "10115 Berlin")
        )
        val v3 = DispenseRequestCommunicationPayloadV3ErpModel(
            address = "Hauptstr. 1",
            postcode = "10115",
            city = "Berlin",
            country = "DE"
        )
        val delivery = DispenseRequestDeliveryPayloadErpModel(
            address = "Hauptstr. 1",
            city = "Berlin"
        )

        assertEquals("Hauptstr. 1, 10115 Berlin", v1.dispenseDeliveryAddress())
        assertEquals("Hauptstr. 1, 10115 Berlin, DE", v3.dispenseDeliveryAddress())
        assertEquals("Hauptstr. 1, Berlin", delivery.dispenseDeliveryAddress())
    }

    @Test
    fun `dispenseDeliveryAddress is null without an address`() {
        assertNull(DispenseRequestShipmentPayloadErpModel().dispenseDeliveryAddress())
        assertNull(DispenseRequestCommunicationPayloadV1ErpModel(address = emptyList()).dispenseDeliveryAddress())
        assertNull(CommunicationReplyTextPayloadErpModel(text = "Hallo").dispenseDeliveryAddress())
        assertNull(null.dispenseDeliveryAddress())
    }

    @Test
    fun `userVisibleText resolves text for DispenseRequestCommunicationPayloadV3ErpModel`() {
        val payloadWithText = DispenseRequestCommunicationPayloadV3ErpModel(
            text = "Please leave at front door"
        )
        val payloadWithBlankText = DispenseRequestCommunicationPayloadV3ErpModel(
            text = "   "
        )
        val payloadWithoutText = DispenseRequestCommunicationPayloadV3ErpModel(
            text = null
        )

        assertEquals("Please leave at front door", payloadWithText.userVisibleText())
        assertNull(payloadWithBlankText.userVisibleText())
        assertNull(payloadWithoutText.userVisibleText())
    }

    @Test
    fun `legacy v1 reply payload splits into CommResV3 payloads carrying the text without a text card`() {
        val payload = CommunicationReplyPayloadV1ErpModel(
            version = 1,
            communicationType = CommunicationTypeErpModel.Text,
            transactionID = "tx-1",
            infoText = "Bitte klingeln",
            url = "https://example.com",
            pickUpCodeHR = "HR-123",
            pickUpCodeDMC = "DMC-123"
        )

        val actual = payload.toCommResV3Payloads()

        assertEquals(3, actual.size)
        val link = assertIs<CommunicationReplyLinkPayloadErpModel>(actual[0])
        val hr = assertIs<CommunicationReplyPickupCodeHRPayloadErpModel>(actual[1])
        val dmc = assertIs<CommunicationReplyPickupCodeDMCPayloadErpModel>(actual[2])
        assertEquals("Bitte klingeln", link.text)
        assertEquals("https://example.com", link.url)
        assertEquals("Bitte klingeln", hr.text)
        assertEquals("HR-123", hr.pickUpCode)
        assertEquals("Bitte klingeln", dmc.text)
        assertEquals("DMC-123", dmc.pickUpCodeDmc)
    }

    @Test
    fun `legacy v1 reply payload with link and code and text maps to link and code only`() {
        val payload = CommunicationReplyPayloadV1ErpModel(
            version = 1,
            transactionID = "tx-1",
            infoText = "Bitte klingeln",
            url = "https://example.com",
            pickUpCodeDMC = "DMC-123"
        )

        val actual = payload.toCommResV3Payloads()

        assertEquals(2, actual.size)
        assertIs<CommunicationReplyLinkPayloadErpModel>(actual[0])
        assertIs<CommunicationReplyPickupCodeDMCPayloadErpModel>(actual[1])
    }

    @Test
    fun `legacy v1 reply payload without link or code maps to text`() {
        val payload = CommunicationReplyPayloadV1ErpModel(version = 1, transactionID = "tx-1", infoText = "Hallo")

        val actual = payload.toCommResV3Payloads()

        assertEquals(1, actual.size)
        assertEquals("Hallo", assertIs<CommunicationReplyTextPayloadErpModel>(actual[0]).text)
    }

    @Test
    fun `version 1 mapped link payload keeps its text for CommResV3`() {
        val payload = CommunicationReplyLinkPayloadErpModel(
            version = 1,
            communicationType = CommunicationTypeErpModel.Link,
            transactionID = "tx-2",
            text = "Bitte hier öffnen",
            url = "https://example.com"
        )

        assertEquals(listOf(payload), payload.toCommResV3Payloads())
    }

    @Test
    fun `empty pharmacy reply is kept in CommResV3 timeline`() {
        val time = Clock.System.now()
        val order = OrderUseCaseData.OrderDetail(
            orderId = "order-1",
            taskDetailedBundles = emptyList(),
            sentOn = time,
            pharmacy = OrderUseCaseData.Pharmacy(id = "pharmacy-1", name = "Test Pharmacy")
        )
        val emptyMessage = OrderUseCaseData.Message(
            communicationId = "message-1",
            sentOn = time,
            content = null,
            pickUpCodeDMC = null,
            pickUpCodeHR = null,
            link = null,
            consumed = false,
            prescriptions = emptyList()
        )

        val actual = order.toCommResV3OrderModel(messages = listOf(emptyMessage))

        assertEquals(2, actual.cards.size)
        assertTrue(actual.cards.any { it is OrderUseCaseData.OrderCardErpModel.PharmacyReplyCard })
    }

    @Test
    fun `CommResV3 timeline is oldest first with the dispense request on top`() {
        val sentOn = Instant.parse("2026-10-12T10:00:00Z")
        val order = OrderUseCaseData.OrderDetail(
            orderId = "order-1",
            taskDetailedBundles = emptyList(),
            sentOn = sentOn,
            pharmacy = OrderUseCaseData.Pharmacy(id = "pharmacy-1", name = "Test Pharmacy")
        )
        // the earliest reply is dated before the dispense request, e.g. by a pharmacy clock running behind
        val replies = listOf("09:00", "11:00", "12:00").map { time ->
            OrderUseCaseData.Message(
                communicationId = "message-$time",
                sentOn = Instant.parse("2026-10-12T$time:00Z"),
                content = null,
                pickUpCodeDMC = null,
                pickUpCodeHR = null,
                link = null,
                consumed = false,
                prescriptions = emptyList()
            )
        }

        val actual = order.toCommResV3OrderModel(messages = replies)

        assertEquals(
            listOf("message-09:00", "message-11:00", "message-12:00"),
            actual.cards.drop(1).map { (it as OrderUseCaseData.OrderCardErpModel.PharmacyReplyCard).message.communicationId }
        )
        assertIs<OrderUseCaseData.OrderCardErpModel.DispenseRequestCard>(actual.cards.first())
    }

    // The request is sent by the user, so unread replies of the order must not mark it as unread
    @Test
    fun `CommResV3 request cards are always seen`() {
        val order = OrderUseCaseData.OrderDetail(
            orderId = "order-1",
            taskDetailedBundles = emptyList(),
            sentOn = Instant.parse("2026-10-12T10:00:00Z"),
            pharmacy = OrderUseCaseData.Pharmacy(id = "pharmacy-1", name = "Test Pharmacy"),
            hasUnreadMessages = true,
            requestPayload = DispenseRequestCommunicationPayloadV3ErpModel(text = "Please leave at front door")
        )

        val actual = order.toCommResV3OrderModel(messages = emptyList())

        assertEquals(2, actual.cards.size)
        assertTrue(actual.cards.all { it.hasSeen })
        // The dispense request starts the order, the text sent with it follows
        assertIs<OrderUseCaseData.OrderCardErpModel.DispenseRequestCard>(actual.cards[0])
        assertIs<OrderUseCaseData.OrderCardErpModel.UserReplyCard>(actual.cards[1])
    }
}
