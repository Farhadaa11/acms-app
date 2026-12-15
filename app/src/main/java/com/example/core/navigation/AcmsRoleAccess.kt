package com.example.core.navigation

enum class AcmsRole {
    CITIZEN,
    STAFF,
    FINANCE,
    ADMIN;

    companion object {
        fun parseAll(rawRoles: Set<String>): Set<AcmsRole> =
            rawRoles.mapNotNull { raw ->
                entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) }
            }.toSet()
    }
}

enum class AcmsFeatureDestination {
    WELCOME,
    LOGIN,
    FORGOT_PASSWORD,
    PORTAL_HOME,
    CONSULAR_SERVICES,
    CITIZEN_PROFILE,
    POSTAL_ADDRESS,
    APPLICATION_DRAFTS,
    IDENTITY_DOCUMENTS_OCR,
    FACE_VERIFICATION,
    VIDEO_LIVENESS,
    INVOICES,
    PAYMENTS,
    POSTAL_TRACKING,
    NOTIFICATIONS,
    STAFF_REVIEW,
}

/**
 * Client-side navigation guard mirroring mandatory backend RBAC rules.
 * In particular, FINANCE role is strictly blocked from identity documents, OCR, face, video, and application forms.
 */
object AcmsRolePolicy {
    private val financeForbiddenDestinations = setOf(
        AcmsFeatureDestination.CITIZEN_PROFILE,
        AcmsFeatureDestination.APPLICATION_DRAFTS,
        AcmsFeatureDestination.IDENTITY_DOCUMENTS_OCR,
        AcmsFeatureDestination.FACE_VERIFICATION,
        AcmsFeatureDestination.VIDEO_LIVENESS,
        AcmsFeatureDestination.STAFF_REVIEW,
    )

    private val staffOnlyDestinations = setOf(
        AcmsFeatureDestination.STAFF_REVIEW,
    )

    fun isDestinationPermitted(
        destination: AcmsFeatureDestination,
        roles: Set<AcmsRole>,
    ): Boolean {
        if (roles.isEmpty()) {
            return destination in setOf(
                AcmsFeatureDestination.WELCOME,
                AcmsFeatureDestination.LOGIN,
                AcmsFeatureDestination.FORGOT_PASSWORD,
                AcmsFeatureDestination.CONSULAR_SERVICES,
            )
        }

        val isAdmin = AcmsRole.ADMIN in roles
        val isStaff = AcmsRole.STAFF in roles
        val isFinanceOnly = AcmsRole.FINANCE in roles &&
            AcmsRole.CITIZEN !in roles &&
            !isStaff &&
            !isAdmin

        if (isFinanceOnly && destination in financeForbiddenDestinations) {
            return false
        }

        if (destination in staffOnlyDestinations && !isStaff && !isAdmin) {
            return false
        }

        return true
    }
}
