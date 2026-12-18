package com.example.account

import com.example.registration.FaceCameraMetaDto
import com.example.registration.FaceChallengeResponse
import com.example.registration.FacePromptDto
import com.example.registration.FaceStepResponse
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class AccountUserDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "username") val username: String = "",
    @Json(name = "email") val email: String? = null,
    @Json(name = "fullName") val fullName: String? = null,
    @Json(name = "role") val role: String? = null,
    @Json(name = "active") val active: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class AccountProfileDto(
    @Json(name = "fullName") val fullName: String = "",
    @Json(name = "fatherName") val fatherName: String = "",
    @Json(name = "phone") val phone: String = "",
    @Json(name = "dateOfBirth") val dateOfBirth: String = "",
    @Json(name = "gender") val gender: String = "MALE",
    @Json(name = "nationality") val nationality: String = "AF",
    @Json(name = "residenceCountry") val residenceCountry: String = "",
    @Json(name = "residenceCity") val residenceCity: String = "",
    @Json(name = "address") val address: String = "",
    @Json(name = "postalCode") val postalCode: String = "",
    @Json(name = "identityDocumentType") val identityDocumentType: String = "TAZKIRA",
    @Json(name = "identityDocumentNumber") val identityDocumentNumber: String = "",
    @Json(name = "householdType") val householdType: String? = null,
    @Json(name = "phoneVerified") val phoneVerified: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class AccountRequestSummaryDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "trackingCode") val trackingCode: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "consulateId") val consulateId: String? = null,
    @Json(name = "serviceId") val serviceId: String? = null,
    @Json(name = "serviceName") val serviceName: String? = null,
    @Json(name = "createdAt") val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class AccountPaymentSummaryDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "reference") val reference: String? = null,
    @Json(name = "trackingCode") val trackingCode: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "amount") val amount: Long? = null,
    @Json(name = "currency") val currency: String? = null,
    @Json(name = "createdAt") val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class AccountMessageSummaryDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "requestId") val requestId: String? = null,
    @Json(name = "trackingCode") val trackingCode: String? = null,
    @Json(name = "body") val body: String = "",
    @Json(name = "createdAt") val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class ConsulateDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "city") val city: String? = null,
    @Json(name = "country") val country: String? = null,
    @Json(name = "timezone") val timezone: String? = null,
)

@JsonClass(generateAdapter = true)
data class FamilyMemberDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "fullName") val fullName: String = "",
    @Json(name = "relationship") val relationship: String = "OTHER",
    @Json(name = "identityDocumentType") val identityDocumentType: String = "TAZKIRA",
    @Json(name = "identityDocumentNumber") val identityDocumentNumber: String = "",
    @Json(name = "fatherName") val fatherName: String? = null,
    @Json(name = "dateOfBirth") val dateOfBirth: String? = null,
    @Json(name = "phone") val phone: String? = null,
    @Json(name = "gender") val gender: String? = null,
    @Json(name = "faceStatus") val faceStatus: String? = null,
    @Json(name = "photoStatus") val photoStatus: String? = null,
    @Json(name = "manualReviewRequired") val manualReviewRequired: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class AccountDashboardResponse(
    @Json(name = "user") val user: AccountUserDto? = null,
    @Json(name = "userId") val userId: String = "",
    @Json(name = "profile") val profile: AccountProfileDto? = null,
    @Json(name = "profileVersion") val profileVersion: String = "",
    @Json(name = "requests") val requests: List<AccountRequestSummaryDto> = emptyList(),
    @Json(name = "payments") val payments: List<AccountPaymentSummaryDto> = emptyList(),
    @Json(name = "messages") val messages: List<AccountMessageSummaryDto> = emptyList(),
    @Json(name = "familyMembers") val familyMembers: List<FamilyMemberDto> = emptyList(),
    @Json(name = "consulates") val consulates: List<ConsulateDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class PatchAccountRequest(
    @Json(name = "expectedUpdatedAt") val expectedUpdatedAt: String,
    @Json(name = "fullName") val fullName: String,
    @Json(name = "fatherName") val fatherName: String,
    @Json(name = "phone") val phone: String,
    @Json(name = "dateOfBirth") val dateOfBirth: String,
    @Json(name = "gender") val gender: String,
    @Json(name = "nationality") val nationality: String,
    @Json(name = "residenceCountry") val residenceCountry: String,
    @Json(name = "residenceCity") val residenceCity: String,
    @Json(name = "address") val address: String,
    @Json(name = "postalCode") val postalCode: String,
    @Json(name = "identityDocumentType") val identityDocumentType: String,
    @Json(name = "identityDocumentNumber") val identityDocumentNumber: String,
)

@JsonClass(generateAdapter = true)
data class PatchAccountResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "profileVersion") val profileVersion: String = "",
)

@JsonClass(generateAdapter = true)
data class ChangePasswordRequest(
    @Json(name = "current") val current: String,
    @Json(name = "next") val next: String,
)

@JsonClass(generateAdapter = true)
data class IdentityDocDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "documentType") val documentType: String = "",
    @Json(name = "side") val side: String? = null,
    @Json(name = "status") val status: String? = null,
    @Json(name = "mimeType") val mimeType: String? = null,
    @Json(name = "fileName") val fileName: String? = null,
    @Json(name = "canDelete") val canDelete: Boolean = true,
    @Json(name = "reviewNote") val reviewNote: String? = null,
    @Json(name = "createdAt") val createdAt: String? = null,
)

@JsonClass(generateAdapter = true)
data class IdentityDocsResponse(
    @Json(name = "requirements") val requirements: List<String> = emptyList(),
    @Json(name = "allowed") val allowed: List<String> = emptyList(),
    @Json(name = "missing") val missing: List<String> = emptyList(),
    @Json(name = "documents") val documents: List<IdentityDocDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class IdentityDocUploadResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "document") val document: IdentityDocDto? = null,
)

@JsonClass(generateAdapter = true)
data class BiometricWithdrawResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "warning") val warning: String? = null,
)

@JsonClass(generateAdapter = true)
data class MessengerLinkStatusResponse(
    @Json(name = "enabled") val enabled: Boolean = false,
    @Json(name = "linked") val linked: Boolean = false,
    @Json(name = "botUsername") val botUsername: String? = null,
)

@JsonClass(generateAdapter = true)
data class MessengerLinkCodeResponse(
    @Json(name = "code") val code: String = "",
    @Json(name = "expiresAt") val expiresAt: String? = null,
    @Json(name = "botUsername") val botUsername: String? = null,
)

@JsonClass(generateAdapter = true)
data class HouseholdTypeRequest(
    @Json(name = "householdType") val householdType: String,
)

@JsonClass(generateAdapter = true)
data class HouseholdTypeResponse(
    @Json(name = "householdType") val householdType: String = "SOLO",
)

@JsonClass(generateAdapter = true)
data class AddFamilyMemberRequest(
    @Json(name = "fullName") val fullName: String,
    @Json(name = "relationship") val relationship: String,
    @Json(name = "identityDocumentType") val identityDocumentType: String,
    @Json(name = "identityDocumentNumber") val identityDocumentNumber: String,
    @Json(name = "fatherName") val fatherName: String? = null,
    @Json(name = "dateOfBirth") val dateOfBirth: String? = null,
    @Json(name = "phone") val phone: String? = null,
    @Json(name = "gender") val gender: String? = null,
)

@JsonClass(generateAdapter = true)
data class AddFamilyMemberResponse(
    @Json(name = "member") val member: FamilyMemberDto? = null,
)

@JsonClass(generateAdapter = true)
data class FamilyDocumentsResponse(
    @Json(name = "documents") val documents: List<IdentityDocDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class FamilyPhotoUploadRequest(
    @Json(name = "photo") val photo: String,
    @Json(name = "descriptor") val descriptor: List<Double>,
    @Json(name = "consent") val consent: Boolean,
    @Json(name = "photoFeeConsent") val photoFeeConsent: Boolean,
)

@JsonClass(generateAdapter = true)
data class FamilyPhotoUploadResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "status") val status: String? = null,
)

@JsonClass(generateAdapter = true)
data class FamilyFaceStepRequest(
    @Json(name = "challengeId") val challengeId: String,
    @Json(name = "stage") val stage: String,
    @Json(name = "clientMs") val clientMs: Long,
    @Json(name = "frames") val frames: List<List<Double>>,
    @Json(name = "descriptors") val descriptors: List<List<Double>>,
    @Json(name = "camera") val camera: FaceCameraMetaDto,
    @Json(name = "consent") val consent: Boolean,
    @Json(name = "multiFace") val multiFace: Int,
    @Json(name = "prompts") val prompts: List<FacePromptDto>? = null,
)

@JsonClass(generateAdapter = true)
data class FamilyFaceVerifyRequest(
    @Json(name = "challengeId") val challengeId: String,
)

@JsonClass(generateAdapter = true)
data class FamilyFaceVerifyResponse(
    @Json(name = "status") val status: String = "",
    @Json(name = "manualReviewRequired") val manualReviewRequired: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class AccountOkResponse(
    @Json(name = "ok") val ok: Boolean = false,
    @Json(name = "message") val message: String? = null,
)

interface AccountApiService {
    @GET("account")
    suspend fun getAccount(): AccountDashboardResponse

    @PATCH("account")
    suspend fun patchAccount(@Body request: PatchAccountRequest): PatchAccountResponse

    @POST("account/password")
    suspend fun changePassword(@Body request: ChangePasswordRequest): AccountOkResponse

    @GET("account/identity-docs")
    suspend fun getIdentityDocs(): IdentityDocsResponse

    @Multipart
    @POST("account/identity-docs")
    suspend fun uploadIdentityDoc(
        @Part file: MultipartBody.Part,
        @Part("documentType") documentType: RequestBody,
        @Part("side") side: RequestBody,
    ): IdentityDocUploadResponse

    @GET("account/identity-docs/{identityId}")
    suspend fun downloadIdentityDoc(@Path("identityId") identityId: String): Response<ResponseBody>

    @DELETE("account/identity-docs/{identityId}")
    suspend fun deleteIdentityDoc(@Path("identityId") identityId: String): AccountOkResponse

    @GET("face/photo/{userId}")
    suspend fun getFacePhoto(@Path("userId") userId: String): Response<ResponseBody>

    @DELETE("account/biometric")
    suspend fun withdrawBiometricConsent(): BiometricWithdrawResponse

    @GET("messenger/link")
    suspend fun getMessengerLink(): MessengerLinkStatusResponse

    @POST("messenger/link")
    suspend fun createMessengerLinkCode(@Body body: Map<String, String> = emptyMap()): MessengerLinkCodeResponse

    @DELETE("messenger/link")
    suspend fun unlinkMessenger(): AccountOkResponse

    @PATCH("account/household")
    suspend fun updateHouseholdType(@Body request: HouseholdTypeRequest): HouseholdTypeResponse

    @POST("account/family")
    suspend fun addFamilyMember(@Body request: AddFamilyMemberRequest): AddFamilyMemberResponse

    @DELETE("account/family")
    suspend fun deleteFamilyMember(@Query("id") memberId: String): AccountOkResponse

    @GET("account/family/{memberId}/documents")
    suspend fun getFamilyMemberDocuments(@Path("memberId") memberId: String): FamilyDocumentsResponse

    @Multipart
    @POST("account/family/{memberId}/documents")
    suspend fun uploadFamilyMemberDocument(
        @Path("memberId") memberId: String,
        @Part file: MultipartBody.Part,
        @Part("documentType") documentType: RequestBody,
        @Part("side") side: RequestBody,
    ): IdentityDocUploadResponse

    @GET("account/family/{memberId}/documents/{familyDocId}")
    suspend fun downloadFamilyMemberDocument(
        @Path("memberId") memberId: String,
        @Path("familyDocId") familyDocId: String,
    ): Response<ResponseBody>

    @POST("account/family/{memberId}/photo")
    suspend fun uploadFamilyMemberPhoto(
        @Path("memberId") memberId: String,
        @Body request: FamilyPhotoUploadRequest,
    ): FamilyPhotoUploadResponse

    @GET("account/family/{memberId}/photo")
    suspend fun getFamilyMemberPhoto(@Path("memberId") memberId: String): Response<ResponseBody>

    @POST("account/family/{memberId}/face/challenge")
    suspend fun createFamilyFaceChallenge(
        @Path("memberId") memberId: String,
        @Body body: Map<String, String> = emptyMap(),
    ): FaceChallengeResponse

    @POST("account/family/{memberId}/face/step")
    suspend fun submitFamilyFaceStep(
        @Path("memberId") memberId: String,
        @Body request: FamilyFaceStepRequest,
    ): FaceStepResponse

    @POST("account/family/{memberId}/face/verify")
    suspend fun verifyFamilyFace(
        @Path("memberId") memberId: String,
        @Body request: FamilyFaceVerifyRequest,
    ): FamilyFaceVerifyResponse

    @DELETE("account/family/{memberId}/biometric")
    suspend fun withdrawFamilyBiometric(@Path("memberId") memberId: String): AccountOkResponse
}
