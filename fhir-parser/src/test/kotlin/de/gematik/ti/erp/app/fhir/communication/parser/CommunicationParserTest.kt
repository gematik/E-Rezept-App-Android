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

package de.gematik.ti.erp.app.fhir.communication.parser

import de.gematik.ti.erp.app.data.DispenseCommTestBundleV1_4
import de.gematik.ti.erp.app.data.MixedBundleV1_2Json
import de.gematik.ti.erp.app.data.MixedBundleV1_4Json
import de.gematik.ti.erp.app.data.ReplyCommTestBundleV1_4
import de.gematik.ti.erp.app.data.SingleDispenseCommV1_2
import de.gematik.ti.erp.app.data.SingleDispenseCommV1_4
import de.gematik.ti.erp.app.data.SingleReplyCommV1_2
import de.gematik.ti.erp.app.data.SingleReplyCommV1_3
import de.gematik.ti.erp.app.data.SingleReplyCommV1_4
import de.gematik.ti.erp.app.data.communication_diga_dispense_1_5
import de.gematik.ti.erp.app.data.communication_dispense_1_5
import de.gematik.ti.erp.app.data.communication_dispense_with_payload_1_5
import de.gematik.ti.erp.app.data.communication_reply_1_5
import de.gematik.ti.erp.app.data.communication_reply_bundle_1_5
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.digaDispense_1_5_withPayloadSingleBundle
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.digaDispense_1_5_withPayloadSingleBundle2
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.dispenseEntryV1_4Bundle
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.dispense_1_5_SingleBundle
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.mixedBundleV1_2Model
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.mixedBundleV1_4Model
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.replyCommunication_1_5_singleBundle
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.replyEntriesV1_4Bundle
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.singleDispenseV1_2Model
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.singleDispenseV1_4Model
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.singleReplyV1_2Model
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.singleReplyV1_3Model
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationErpTestData.singleReplyV1_4Model
import de.gematik.ti.erp.app.fhir.communication.mocks.FhirCommunicationReplyBundleTestData.replyBundle
import de.gematik.ti.erp.app.fhir.communication.util.wrapCommunicationInBundle
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CommunicationParserTest {

    private val communicationParser = CommunicationParser()
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `test parser for reply communication bundle v1_4`() {
        val bundle = json.parseToJsonElement(ReplyCommTestBundleV1_4)
        val result = communicationParser.extract(bundle)

        assertEquals(replyEntriesV1_4Bundle, result)
    }

    @Test
    fun `test parser for dispense communication bundle v1_4`() {
        val bundle = json.parseToJsonElement(DispenseCommTestBundleV1_4)
        val result = communicationParser.extract(bundle)

        assertEquals(dispenseEntryV1_4Bundle, result)
    }

    @Test
    fun `test parser with mixed content bundle with v1_4`() {
        val bundle = json.parseToJsonElement(MixedBundleV1_4Json)
        val result = communicationParser.extract(bundle)

        assertEquals(mixedBundleV1_4Model, result)
    }

    @Test
    fun `test parser with mixed content bundle with v1_2`() {
        val bundle = json.parseToJsonElement(MixedBundleV1_2Json)
        val result = communicationParser.extract(bundle)

        assertEquals(mixedBundleV1_2Model, result)
    }

    @Test
    fun `test parser with single reply communication v1_4`() {
        val communicationJson = json.parseToJsonElement(SingleReplyCommV1_4)
        val result = communicationParser.extract(communicationJson)

        assertEquals(singleReplyV1_4Model, result)
    }

    @Test
    fun `test parser with single reply communication v1_3`() {
        val communicationJson = json.parseToJsonElement(SingleReplyCommV1_3)
        val result = communicationParser.extract(communicationJson)

        assertEquals(singleReplyV1_3Model, result)
    }

    @Test
    fun `test parser with single reply communication v1_2`() {
        val communicationJson = json.parseToJsonElement(SingleReplyCommV1_2)
        val result = communicationParser.extract(communicationJson)

        assertEquals(singleReplyV1_2Model, result)
    }

    @Test
    fun `test parser with single dispense communication v1_4`() {
        val communicationJson = json.parseToJsonElement(SingleDispenseCommV1_4)
        val result = communicationParser.extract(communicationJson)

        assertEquals(singleDispenseV1_4Model, result)
    }

    @Test
    fun `test parser with single dispense communication v1_2`() {
        val communicationJson = json.parseToJsonElement(SingleDispenseCommV1_2)
        val result = communicationParser.extract(communicationJson)

        assertEquals(singleDispenseV1_2Model, result)
    }

    @Test
    fun `test parse dispense with payload 1_5 version`() {
        val communicationJson = wrapCommunicationInBundle(
            communication = Json.parseToJsonElement(communication_dispense_with_payload_1_5)
        )
        val result = communicationParser.extract(communicationJson)
        assertEquals(dispense_1_5_SingleBundle, result)
    }

    @Test
    fun `test parse dispense-diga without payload 1_5 version`() {
        val communicationJson = wrapCommunicationInBundle(
            communication = Json.parseToJsonElement(communication_diga_dispense_1_5)
        )
        val communicationJson2 = wrapCommunicationInBundle(
            communication = Json.parseToJsonElement(communication_dispense_1_5)
        )
        val result = communicationParser.extract(communicationJson)
        val result2 = communicationParser.extract(communicationJson2)
        assertEquals(digaDispense_1_5_withPayloadSingleBundle, result)
        assertEquals(digaDispense_1_5_withPayloadSingleBundle2, result2)
    }

    @Test
    fun `test parse reply 1_5 version`() {
        val communicationJson = wrapCommunicationInBundle(
            communication = Json.parseToJsonElement(communication_reply_1_5)
        )
        val result = communicationParser.extract(communicationJson)
        assertEquals(replyCommunication_1_5_singleBundle, result)
    }

    @Test
    fun `test parse reply bundle 1_4 and 1_5 version`() {
        val communicationJson = Json.parseToJsonElement(communication_reply_bundle_1_5)
        val result = communicationParser.extract(communicationJson)
        assertEquals(replyBundle, result)
    }

    @Test
    fun `next page url is extracted from the bundle links`() {
        val nextPageUrl = "https://erp-test.zentral.erp.splitdns.ti-dienste.de/Communication?_sort=sent&_count=50&__offset=50"
        val bundle = json.parseToJsonElement(ReplyCommTestBundleV1_4).withLinks(
            "self" to "https://erp-test.zentral.erp.splitdns.ti-dienste.de/Communication?_sort=sent&_count=50",
            "next" to nextPageUrl
        )

        val result = communicationParser.extract(bundle)

        assertEquals(replyEntriesV1_4Bundle.copy(nextPageUrl = nextPageUrl), result)
    }

    @Test
    fun `next page url is extracted from a bundle without entries`() {
        val nextPageUrl = "https://erp-test.zentral.erp.splitdns.ti-dienste.de/Communication?_sort=sent&_count=50&__offset=50"
        val bundle = json.parseToJsonElement("""{"resourceType":"Bundle","type":"searchset"}""").withLinks("next" to nextPageUrl)

        val result = communicationParser.extract(bundle)

        assertEquals(nextPageUrl, result?.nextPageUrl)
    }

    @Test
    fun `next page url is null on the last page`() {
        val bundle = json.parseToJsonElement(ReplyCommTestBundleV1_4).withLinks(
            "self" to "https://erp-test.zentral.erp.splitdns.ti-dienste.de/Communication?_sort=sent&_count=50"
        )

        val result = communicationParser.extract(bundle)

        assertNull(result?.nextPageUrl)
    }

    private fun JsonElement.withLinks(vararg links: Pair<String, String>): JsonElement =
        JsonObject(
            jsonObject + (
                "link" to JsonArray(
                    links.map { (relation, url) ->
                        JsonObject(mapOf("relation" to JsonPrimitive(relation), "url" to JsonPrimitive(url)))
                    }
                )
                )
        )
}
