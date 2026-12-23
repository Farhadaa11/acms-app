package com.example.registration

import com.example.auth.InputValidator
import com.example.core.network.AcmsErrorParser
import com.example.core.network.ApiErrorEnvelope
import kotlinx.coroutines.sync.Mutex
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

enum class RegistrationTrack(val apiValue: String) {
    AFGHAN("AFGHAN"),
    NON_AFGHAN("NON_AFGHAN"),
}

enum class IdentityDocType(val apiValue: String) {
    TAZKIRA("TAZKIRA"),
    PASSPORT("PASSPORT"),
    AMAYESH("AMAYESH"),
}

enum class CitizenGender(val apiValue: String) {
    MALE("MALE"),
    FEMALE("FEMALE"),
}

sealed interface RegistrationChallengeOutcome {
    data class Started(
        val challengeId: String,
        val steps: List<String>,
        val expiresAt: String?,
    ) : RegistrationChallengeOutcome

    data class ApiError(val envelope: ApiErrorEnvelope) : RegistrationChallengeOutcome
    data object NetworkUnavailable : RegistrationChallengeOutcome
    data object ServerUnavailable : RegistrationChallengeOutcome
    data object DuplicateIgnored : RegistrationChallengeOutcome
}

sealed interface FaceStepOutcome {
    data class Accepted(
        val next: String?,
        val done: Boolean,
    ) : FaceStepOutcome

    data class SoftRetryRequired(val envelope: ApiErrorEnvelope) : FaceStepOutcome
    data class ResetChallengeSteps(val newSteps: List<String>, val envelope: ApiErrorEnvelope) : FaceStepOutcome
    data class InvalidOrBusy(val envelope: ApiErrorEnvelope) : FaceStepOutcome
    data class Locked(val envelope: ApiErrorEnvelope) : FaceStepOutcome
    data class ApiError(val envelope: ApiErrorEnvelope) : FaceStepOutcome
    data object InvalidLocalPayload : FaceStepOutcome
    data object NetworkUnavailable : FaceStepOutcome
    data object ServerUnavailable : FaceStepOutcome
    data object DuplicateIgnored : FaceStepOutcome
}

sealed interface RegisterSubmitOutcome {
    data class PendingEmailVerification(
        val challengeId: String,
        val email: String,
        val message: String?,
    ) : RegisterSubmitOutcome

    data class ApiError(val envelope: ApiErrorEnvelope) : RegisterSubmitOutcome
    data class LocalValidationError(val fieldKey: String) : RegisterSubmitOutcome
    data object NetworkUnavailable : RegisterSubmitOutcome
    data object ServerUnavailable : RegisterSubmitOutcome
    data object DuplicateIgnored : RegisterSubmitOutcome
}

sealed interface EmailVerifyOutcome {
    data class Verified(val next: String?, val message: String?, val status: String? = null, val token: String? = null) : EmailVerifyOutcome
    data class ApiError(val envelope: ApiErrorEnvelope) : EmailVerifyOutcome
    data object NetworkUnavailable : EmailVerifyOutcome
    data object ServerUnavailable : EmailVerifyOutcome
    data object DuplicateIgnored : EmailVerifyOutcome
}

sealed interface EmailResendOutcome {
    data class Sent(val challengeId: String, val message: String?) : EmailResendOutcome
    data class ApiError(val envelope: ApiErrorEnvelope) : EmailResendOutcome
    data object NetworkUnavailable : EmailResendOutcome
    data object ServerUnavailable : EmailResendOutcome
    data object DuplicateIgnored : EmailResendOutcome
}

interface AcmsRegistrationRepository {
    suspend fun identityStatus(token: String): Map<String, String?> = emptyMap()
    suspend fun startFaceChallenge(): RegistrationChallengeOutcome
    suspend fun submitFaceStep(request: FaceStepRequest): FaceStepOutcome
    suspend fun submitRegistration(request: RegisterRequest): RegisterSubmitOutcome
    suspend fun resendEmailVerification(email: String): EmailResendOutcome
    suspend fun verifyEmail(email: String, challengeId: String, code: String): EmailVerifyOutcome
}

/**
 * Coordinates the 6-stage Laravel `/api/auth/` registration contract (`mobile-fa.md` Section 4).
 * Never synthesizes 128-d vectors, never ignores soft/401/409/423 biometric recovery signals,
 * and never proceeds to login before `emailVerified == true`.
 */
class RegistrationRepository(
    private val apiService: RegistrationApiService,
) : AcmsRegistrationRepository {

    override suspend fun identityStatus(token: String) = apiService.identityStatus(mapOf("token" to token))
    private val mutex = Mutex()

    override suspend fun startFaceChallenge(): RegistrationChallengeOutcome {
        if (!mutex.tryLock()) return RegistrationChallengeOutcome.DuplicateIgnored
        return try {
            val res = apiService.createFaceChallenge()
            if (res.challengeId.isBlank() || res.steps.size < 4) {
                RegistrationChallengeOutcome.ServerUnavailable
            } else {
                RegistrationChallengeOutcome.Started(
                    challengeId = res.challengeId,
                    steps = res.steps,
                    expiresAt = res.expiresAt,
                )
            }
        } catch (http: HttpException) {
            RegistrationChallengeOutcome.ApiError(AcmsErrorParser.parseHttpException(http))
        } catch (_: SocketTimeoutException) {
            RegistrationChallengeOutcome.NetworkUnavailable
        } catch (_: IOException) {
            RegistrationChallengeOutcome.NetworkUnavailable
        } catch (_: Exception) {
            RegistrationChallengeOutcome.ServerUnavailable
        } finally {
            mutex.unlock()
        }
    }

    override suspend fun submitFaceStep(request: FaceStepRequest): FaceStepOutcome {
        val stage = FaceStage.entries.firstOrNull { it.apiValue == request.stage }
            ?: return FaceStepOutcome.InvalidLocalPayload
        if (!isValidFaceStepPayload(stage, request)) {
            return FaceStepOutcome.InvalidLocalPayload
        }
        if (!mutex.tryLock()) return FaceStepOutcome.DuplicateIgnored
        return try {
            val res = apiService.submitFaceStep(request)
            if (res.ok) {
                FaceStepOutcome.Accepted(next = res.next, done = res.done)
            } else {
                FaceStepOutcome.ServerUnavailable
            }
        } catch (http: HttpException) {
            val env = AcmsErrorParser.parseHttpException(http)
            when {
                env.httpStatus == 423 || env.locked -> FaceStepOutcome.Locked(env)
                env.httpStatus == 409 || env.normalizedCode == "INVALID_OR_BUSY" -> FaceStepOutcome.InvalidOrBusy(env)
                env.httpStatus == 401 && env.resetSteps.isNotEmpty() ->
                    FaceStepOutcome.ResetChallengeSteps(env.resetSteps, env)
                env.httpStatus == 422 && env.soft -> FaceStepOutcome.SoftRetryRequired(env)
                else -> FaceStepOutcome.ApiError(env)
            }
        } catch (_: SocketTimeoutException) {
            FaceStepOutcome.NetworkUnavailable
        } catch (_: IOException) {
            FaceStepOutcome.NetworkUnavailable
        } catch (_: Exception) {
            FaceStepOutcome.ServerUnavailable
        } finally {
            mutex.unlock()
        }
    }

    override suspend fun submitRegistration(request: RegisterRequest): RegisterSubmitOutcome {
        validateRegistrationRequest(request)?.let { invalidKey ->
            return RegisterSubmitOutcome.LocalValidationError(invalidKey)
        }
        if (!mutex.tryLock()) return RegisterSubmitOutcome.DuplicateIgnored
        return try {
            val res = apiService.register(request)
            if (res.challengeId.isNullOrBlank() && res.status != "pending_email") {
                RegisterSubmitOutcome.ServerUnavailable
            } else {
                RegisterSubmitOutcome.PendingEmailVerification(
                    challengeId = res.challengeId.orEmpty(),
                    email = res.email?.takeIf { it.isNotBlank() } ?: request.email,
                    message = res.message,
                )
            }
        } catch (http: HttpException) {
            RegisterSubmitOutcome.ApiError(AcmsErrorParser.parseHttpException(http))
        } catch (_: SocketTimeoutException) {
            RegisterSubmitOutcome.NetworkUnavailable
        } catch (_: IOException) {
            RegisterSubmitOutcome.NetworkUnavailable
        } catch (_: Exception) {
            RegisterSubmitOutcome.ServerUnavailable
        } finally {
            mutex.unlock()
        }
    }

    override suspend fun resendEmailVerification(email: String): EmailResendOutcome {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return EmailResendOutcome.ApiError(
                ApiErrorEnvelope(httpStatus = 422, errors = mapOf("email" to listOf("Invalid email"))),
            )
        }
        if (!mutex.tryLock()) return EmailResendOutcome.DuplicateIgnored
        return try {
            val res = apiService.resendEmailVerification(EmailResendRequest(cleanEmail))
            if (res.challengeId.isBlank()) {
                EmailResendOutcome.ServerUnavailable
            } else {
                EmailResendOutcome.Sent(challengeId = res.challengeId, message = res.message)
            }
        } catch (http: HttpException) {
            EmailResendOutcome.ApiError(AcmsErrorParser.parseHttpException(http))
        } catch (_: SocketTimeoutException) {
            EmailResendOutcome.NetworkUnavailable
        } catch (_: IOException) {
            EmailResendOutcome.NetworkUnavailable
        } catch (_: Exception) {
            EmailResendOutcome.ServerUnavailable
        } finally {
            mutex.unlock()
        }
    }

    override suspend fun verifyEmail(
        email: String,
        challengeId: String,
        code: String,
    ): EmailVerifyOutcome {
        val cleanCode = InputValidator.normalizeDigits(code.trim())
        if (!InputValidator.isValidSixDigitOtp(cleanCode) || challengeId.isBlank()) {
            return EmailVerifyOutcome.ApiError(
                ApiErrorEnvelope(httpStatus = 422, errors = mapOf("code" to listOf("Invalid code"))),
            )
        }
        if (!mutex.tryLock()) return EmailVerifyOutcome.DuplicateIgnored
        return try {
            val res = apiService.verifyEmail(
                EmailVerifyRequest(
                    email = email.trim(),
                    challengeId = challengeId.trim(),
                    code = cleanCode,
                ),
            )
            if (res.emailVerified) {
                EmailVerifyOutcome.Verified(next = res.next, message = res.message, status = res.identityVerificationStatus, token = res.reviewToken)
            } else {
                EmailVerifyOutcome.ServerUnavailable
            }
        } catch (http: HttpException) {
            EmailVerifyOutcome.ApiError(AcmsErrorParser.parseHttpException(http))
        } catch (_: SocketTimeoutException) {
            EmailVerifyOutcome.NetworkUnavailable
        } catch (_: IOException) {
            EmailVerifyOutcome.NetworkUnavailable
        } catch (_: Exception) {
            EmailVerifyOutcome.ServerUnavailable
        } finally {
            mutex.unlock()
        }
    }

    private fun isValidFaceStepPayload(stage: FaceStage, req: FaceStepRequest): Boolean {
        if (req.challengeId.isBlank()) return false
        if (req.clientMs < stage.minClientMs) return false
        if (stage == FaceStage.FACE && !req.consent) return false
        if (req.descriptors.size !in stage.minDescriptors..stage.maxDescriptors) return false
        if (req.descriptors.any { vec -> vec.size != 128 || vec.any { !it.isFinite() } }) return false
        if (req.frames.size !in 6..700) return false
        var lastT = Double.NEGATIVE_INFINITY
        for (frame in req.frames) {
            if (frame.size != 11 || frame.any { !it.isFinite() }) return false
            if (frame[0] <= lastT) return false
            lastT = frame[0]
        }
        if (stage != FaceStage.FACE) {
            val prompts = req.prompts ?: return false
            if (prompts.size != 2 || prompts.any { it.step.isBlank() }) return false
        }
        return true
    }

    private fun validateRegistrationRequest(req: RegisterRequest): String? {
        if (req.challengeId.isBlank()) return "challengeId"
        if (!req.consent) return "consent"
        if (!req.photoFeeConsent) return "photoFeeConsent"
        val isAfghanTrack = req.track == RegistrationTrack.AFGHAN.apiValue
        val isAfghanNat = req.nationality.equals("AF", ignoreCase = true)
        if (isAfghanTrack != isAfghanNat) return "track"
        if (req.fullName.isBlank()) return "fullName"
        if (req.fatherName.isBlank()) return "fatherName"
        if (!InputValidator.validateProfilePhone(req.phone)) return "phone"
        if (!InputValidator.validateIsoDate(req.dateOfBirth)) return "dateOfBirth"
        if (req.gender != "MALE" && req.gender != "FEMALE") return "gender"
        if (req.nationality.isBlank()) return "nationality"
        if (req.residenceCountry.isBlank()) return "residenceCountry"
        if (req.residenceCity.isBlank()) return "residenceCity"
        if (req.address.isBlank()) return "address"
        if (!InputValidator.validatePostalCode(req.postalCode)) return "postalCode"
        if (req.identityDocumentType.isBlank()) return "identityDocumentType"
        if (!InputValidator.validateDocumentNumber(req.identityDocumentNumber)) return "identityDocumentNumber"
        if (!InputValidator.validateRegistrationUsername(req.username)) return "username"
        if (InputValidator.validateRegistrationPassword(req.password) != null) return "password"
        if (req.password != req.confirmPassword) return "confirmPassword"
        if (!InputValidator.validateEmail(req.email)) return "email"
        if (!req.photo.startsWith("data:image/")) return "photo"
        if (req.photoDescriptor.size != 128 || req.photoDescriptor.any { !it.isFinite() }) return "photoDescriptor"
        if (req.documentPhoto.isNullOrBlank()) return "docDescriptor"
        if (req.docDescriptor != null) {
            val doc = req.docDescriptor
            if (doc.size != 128 || doc.any { !it.isFinite() }) return "docDescriptor"
        }
        return null
    }
}
