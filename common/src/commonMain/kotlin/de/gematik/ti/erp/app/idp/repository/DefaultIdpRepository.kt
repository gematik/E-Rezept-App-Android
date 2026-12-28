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

package de.gematik.ti.erp.app.idp.repository

import de.gematik.ti.erp.app.Requirement
import de.gematik.ti.erp.app.database.api.IdpConfigurationLocalDataSource
import de.gematik.ti.erp.app.database.api.UserAuthenticationLocalDataSource
import de.gematik.ti.erp.app.idp.IdpConfigurationErpModel
import de.gematik.ti.erp.app.idp.api.models.Challenge
import de.gematik.ti.erp.app.idp.api.models.IdpDiscoveryInfo
import de.gematik.ti.erp.app.idp.api.models.IdpNonce
import de.gematik.ti.erp.app.idp.api.models.IdpScope
import de.gematik.ti.erp.app.idp.api.models.IdpState
import de.gematik.ti.erp.app.idp.api.models.JWSPublicKey
import de.gematik.ti.erp.app.idp.api.models.PairingResponseEntries
import de.gematik.ti.erp.app.idp.api.models.PairingResponseEntry
import de.gematik.ti.erp.app.idp.api.models.RemoteFederationIdp
import de.gematik.ti.erp.app.idp.api.models.RemoteFederationIdps
import de.gematik.ti.erp.app.idp.api.models.TokenResponse
import de.gematik.ti.erp.app.idp.api.models.UniversalLinkToken
import de.gematik.ti.erp.app.idp.extension.extractNullableQueryParameter
import de.gematik.ti.erp.app.idp.model.error.GematikResponseError
import de.gematik.ti.erp.app.idp.model.error.GematikResponseError.Companion.parseToError
import de.gematik.ti.erp.app.idp.model.error.GematikResponseError.Companion.parsedUriToError
import de.gematik.ti.erp.app.profile.repository.ProfileIdentifier
import de.gematik.ti.erp.app.userauthentication.model.UserAuthenticationErpModel
import de.gematik.ti.erp.app.vau.extractECPublicKey
import io.github.aakira.napier.Napier
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.Instant
import kotlinx.serialization.json.Json
import org.bouncycastle.cert.X509CertificateHolder
import org.jose4j.base64url.Base64
import org.jose4j.jws.JsonWebSignature
import java.net.HttpURLConnection
import java.net.URI
import java.security.PublicKey

class DefaultIdpRepository(
    private val remoteDataSource: IdpRemoteDataSource,
    private val idpConfigurationLocalDataSource: IdpConfigurationLocalDataSource,
    private val userAuthenticationLocalDataSource: UserAuthenticationLocalDataSource,
    private val accessTokenDataSource: AccessTokenDataSource
) : IdpRepository {
    private val json = Json { ignoreUnknownKeys = true }

    override fun decryptedAccessToken(profileId: ProfileIdentifier): Flow<AccessToken?> = accessTokenDataSource.get(profileId)

    @Requirement(
        "A_21328#1",
        sourceSpecification = "gemSpec_IDP_Frontend",
        rationale = "Store access token in data structure only."
    )
    @Requirement(
        "O.Auth_13#1",
        sourceSpecification = "BSI-eRp-ePA",
        rationale = "Store access token in data structure only."
    )
    override fun saveDecryptedAccessToken(profileId: ProfileIdentifier, accessToken: AccessToken) {
        accessTokenDataSource.save(profileId, accessToken)
    }

    @Requirement(
        "O.Auth_13#2",
        sourceSpecification = "BSI-eRp-ePA",
        rationale = "Store SSO token to encrypted local data source."
    )
    override suspend fun saveUserAuthentication(profileId: ProfileIdentifier, authentication: UserAuthenticationErpModel) {
        userAuthenticationLocalDataSource.saveUserAuthenticationForProfile(profileId, authentication)
    }

    override fun getUserAuthentication(profileId: ProfileIdentifier): Flow<UserAuthenticationErpModel> =
        userAuthenticationLocalDataSource.getUserAuthenticationForProfile(profileId)

    override suspend fun fetchChallenge(
        url: String,
        codeChallenge: String,
        state: String,
        nonce: String,
        isDeviceRegistration: Boolean,
        redirectUri: String
    ): Result<Challenge> =
        remoteDataSource.fetchChallenge(
            url = url,
            codeChallenge = codeChallenge,
            state = state,
            nonce = nonce,
            isDeviceRegistration = isDeviceRegistration,
            redirectUri = redirectUri
        )

    @Requirement(
        "A_20741#1",
        sourceSpecification = "gemSpec_IDP_Frontend",
        rationale = "Discovery document is downloaded."
    )
    /**
     * Returns an unchecked and possible invalid idp configuration parsed from the discovery document.
     */
    override suspend fun loadUncheckedIdpConfiguration(): IdpConfigurationErpModel {
        return idpConfigurationLocalDataSource.getIdpConfiguration() ?: run {
            extractUncheckedIdpConfiguration(
                remoteDataSource.fetchDiscoveryDocument().getOrThrow()
            ).also { idpConfigurationLocalDataSource.saveIdpConfiguration(it) }
        }
    }

    override suspend fun postSignedChallenge(url: String, signedChallenge: String): Result<String> =
        remoteDataSource.postChallenge(url, signedChallenge)

    override suspend fun postUnsignedChallengeWithSso(
        url: String,
        ssoToken: String,
        unsignedChallenge: String
    ): Result<String> =
        remoteDataSource.postChallenge(url, ssoToken, unsignedChallenge)

    override suspend fun postToken(
        url: String,
        keyVerifier: String,
        code: String,
        redirectUri: String
    ): Result<TokenResponse> =
        remoteDataSource.postToken(
            url,
            keyVerifier = keyVerifier,
            code = code,
            redirectUri = redirectUri
        )

    override suspend fun fetchFederationIDList(
        url: String,
        idpPukSigKey: PublicKey
    ): List<RemoteFederationIdp> {
        val jwtResult = remoteDataSource.fetchExternalAuthorizationIDList(url).getOrThrow()
        return extractFederationIdpList(jwtResult.apply { key = idpPukSigKey }.payload)
    }

    override suspend fun fetchIdpPukSig(url: String): Result<JWSPublicKey> =
        remoteDataSource.fetchIdpPukSig(url)

    override suspend fun fetchIdpPukEnc(url: String): Result<JWSPublicKey> =
        remoteDataSource.fetchIdpPukEnc(url)

    private fun parseDiscoveryDocumentBody(body: String): IdpDiscoveryInfo =
        json.decodeFromString(body)

    private fun extractFederationIdpList(payload: String): List<RemoteFederationIdp> {
        return json.decodeFromString<RemoteFederationIdps>(payload).items
    }

    private fun extractUncheckedIdpConfiguration(discoveryDocument: JWSDiscoveryDocument): IdpConfigurationErpModel {
        val x5c = requireNotNull(
            (discoveryDocument.jws.headers?.getObjectHeaderValue("x5c") as? ArrayList<*>)?.firstOrNull() as? String
        ) { "Missing certificate" }
        val certificateHolder = X509CertificateHolder(Base64.decode(x5c))

        discoveryDocument.jws.key = certificateHolder.extractECPublicKey()

        val discoveryDocumentBody = parseDiscoveryDocumentBody(discoveryDocument.jws.payload)

        return IdpConfigurationErpModel(
            authorizationEndpoint = overwriteEndpoint(discoveryDocumentBody.authorizationUrl),
            ssoEndpoint = overwriteEndpoint(discoveryDocumentBody.ssoUrl),
            tokenEndpoint = overwriteEndpoint(discoveryDocumentBody.tokenUrl),
            pairingEndpoint = discoveryDocumentBody.pairingUrl ?: "",
            authenticationEndpoint = overwriteEndpoint(discoveryDocumentBody.authenticationUrl),
            pukIdpEncEndpoint = overwriteEndpoint(discoveryDocumentBody.uriPukIdpEnc),
            pukIdpSigEndpoint = overwriteEndpoint(discoveryDocumentBody.uriPukIdpSig),
            expirationTimestamp = Instant.fromEpochSeconds(discoveryDocumentBody.expirationTime),
            issueTimestamp = Instant.fromEpochSeconds(discoveryDocumentBody.issuedAt),
            certificate = certificateHolder.encoded,
            externalAuthorizationIDsEndpoint = overwriteEndpoint(discoveryDocumentBody.healthInsuranceAppV1Url),
            thirdPartyAuthorizationEndpoint = overwriteEndpoint(discoveryDocumentBody.thirdPartyAuthorizationV1Url),
            federationAuthorizationIDsEndpoint = overwriteEndpoint(discoveryDocumentBody.healthInsuranceAppV2Url),
            federationAuthorizationEndpoint = overwriteEndpoint(discoveryDocumentBody.thirdPartyAuthorizationV2Url)
        )
    }

    private fun overwriteEndpoint(oldEndpoint: String?) =
        oldEndpoint?.replace(".zentral.idp.splitdns.ti-dienste.de", ".app.ti-dienste.de") ?: ""

    override suspend fun postPairing(
        url: String,
        encryptedRegistrationData: String,
        token: String
    ): Result<PairingResponseEntry> =
        remoteDataSource.postPairing(
            url,
            token = token,
            encryptedRegistrationData = encryptedRegistrationData
        )

    override suspend fun getPairing(
        url: String,
        token: String
    ): Result<PairingResponseEntries> =
        remoteDataSource.getPairing(
            url,
            token = token
        )

    override suspend fun deletePairing(
        url: String,
        token: String,
        alias: String
    ): Result<Unit> =
        remoteDataSource.deletePairing(
            url = url,
            token = token,
            alias = alias
        )

    override suspend fun postBiometricAuthenticationData(
        url: String,
        encryptedSignedAuthenticationData: String
    ): Result<String> =
        remoteDataSource.authorizeBiometric(url, encryptedSignedAuthenticationData)

    override suspend fun authorizeExternalHealthInsuranceAppDataAsGiD(
        url: String,
        token: UniversalLinkToken
    ): Result<String> =
        remoteDataSource.authorizeExternalAppDataWithGid(
            url = url,
            code = token.code,
            state = token.state
        )

    // A_21603  Invalidate/delete session data upon logout.
    //          since we have automatic memory management, we can't delete the token.
    //          Due to the use of frameworks we have sensitive data as immutable objects and hence cannot override it
    @Requirement(
        "A_21326#2",
        "A_21327#2",
        sourceSpecification = "gemSpec_IDP_Frontend",
        rationale = "Invalidate, delete session data on logout"
    )
    @Requirement(
        "O.Source_5#3",
        sourceSpecification = "BSI-eRp-ePA",
        rationale = "Invalidate/delete access token and configuration data.",
        codeLines = 4
    )
    override suspend fun invalidate(profileId: ProfileIdentifier) {
        invalidateConfig()
        invalidateDecryptedAccessToken(profileId)
        userAuthenticationLocalDataSource.deleteUserAuthenticationDataForProfile(profileId)
    }

    override suspend fun invalidateConfig() {
        idpConfigurationLocalDataSource.invalidateIdpConfiguration()
    }

    @Requirement(
        "O.Source_5#1",
        "O.Auth_14#1",
        sourceSpecification = "BSI-eRp-ePA",
        rationale = "Invalidates the single sign on token and delete the access token.",
        codeLines = 4
    )
    override suspend fun invalidateSingleSignOnTokenRetainingScope(profileId: ProfileIdentifier) {
        userAuthenticationLocalDataSource.invalidateSingleSignOnTokenForProfile(profileId)
        invalidateDecryptedAccessToken(profileId)
    }

    @Requirement(
        "O.Source_5#2",
        "O.Auth_14#2",
        sourceSpecification = "BSI-eRp-ePA",
        rationale = "Delete unauthorized access token.",
        codeLines = 4
    )
    override fun invalidateDecryptedAccessToken(profileId: ProfileIdentifier) {
        accessTokenDataSource.delete(profileId)
    }

    /**
     * @return URI as a result object
     * @throws GematikResponseError as a result object
     * @param url authentication url
     * @param state initial state
     * @param codeChallenge initial code challenge
     * @param nonce initial nonce
     * @param externalAppId universalLinkIdp authenticatorId
     * @param idpScope default scope
     */
    override suspend fun getGidAuthorizationRedirect(
        url: String,
        state: IdpState,
        codeChallenge: String,
        nonce: IdpNonce,
        externalAppId: String,
        idpScope: IdpScope
    ): Result<URI> {
        try {
            val response = remoteDataSource.getGidAuthorizationRedirectUrl(
                url = url,
                externalAppId = externalAppId,
                codeChallenge = codeChallenge,
                nonce = nonce.nonce,
                state = state.state,
                isPairingScope = idpScope == IdpScope.BiometricPairing
            )
            if (response.code() == HttpURLConnection.HTTP_MOVED_TEMP) {
                val headers = response.headers()
                val redirectUri = requireNotNull(headers["Location"]) {
                    "Missing parameters to get redirect uri"
                }
                val parsedUri = URI(redirectUri)
                return if (parsedUri.extractNullableQueryParameter("error") != null) {
                    val error = parsedUri.parsedUriToError()
                    Napier.e { "error on gid response ${error.gematikErrorText}" }
                    Result.failure(error)
                } else {
                    Napier.d { "success on gid response $parsedUri" }
                    Result.success(parsedUri)
                }
            } else {
                Napier.e { "error on gid response, wrong response code ${response.code()}" }
                val error = response.body().toString()
                return Result.failure(error.parseToError())
            }
        } catch (e: Throwable) {
            Napier.e { "failure on gid response ${e.message}" }
            return Result.failure(GematikResponseError.emptyResponseError(e.message))
        }
    }
}

@JvmInline
value class JWSDiscoveryDocument(val jws: JsonWebSignature)
