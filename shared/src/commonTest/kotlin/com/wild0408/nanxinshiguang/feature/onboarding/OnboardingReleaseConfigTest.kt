package com.wild0408.nanxinshiguang.feature.onboarding

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingReleaseConfigTest {

    @Test
    fun brandNewUserShowsFirstRunMode() {
        assertTrue(
            OnboardingReleaseConfig.shouldShowOnboarding(
                hasCompletedLegacy = false,
                completedOnboardingVersion = 0,
                currentVersion = 2,
            ),
        )
        assertEquals(
            OnboardingExperienceMode.FIRST_RUN,
            OnboardingReleaseConfig.resolveMode(
                hasCompletedLegacy = false,
                completedOnboardingVersion = 0,
                currentVersion = 2,
            ),
        )
    }

    @Test
    fun legacyCompletedUserTriggersMajorUpdateWhenVersionBumped() {
        assertEquals(
            1,
            OnboardingReleaseConfig.effectiveSeenVersion(
                hasCompletedLegacy = true,
                completedOnboardingVersion = 0,
            ),
        )
        assertTrue(
            OnboardingReleaseConfig.shouldShowOnboarding(
                hasCompletedLegacy = true,
                completedOnboardingVersion = 0,
                currentVersion = 2,
            ),
        )
        assertEquals(
            OnboardingExperienceMode.MAJOR_UPDATE,
            OnboardingReleaseConfig.resolveMode(
                hasCompletedLegacy = true,
                completedOnboardingVersion = 0,
                currentVersion = 2,
            ),
        )
    }

    @Test
    fun upToDateUserDoesNotShowUnlessForcedReplay() {
        assertFalse(
            OnboardingReleaseConfig.shouldShowOnboarding(
                hasCompletedLegacy = true,
                completedOnboardingVersion = 2,
                forceReplay = false,
                currentVersion = 2,
            ),
        )
        assertTrue(
            OnboardingReleaseConfig.shouldShowOnboarding(
                hasCompletedLegacy = true,
                completedOnboardingVersion = 2,
                forceReplay = true,
                currentVersion = 2,
            ),
        )
        assertEquals(
            OnboardingExperienceMode.MANUAL_REPLAY,
            OnboardingReleaseConfig.resolveMode(
                hasCompletedLegacy = true,
                completedOnboardingVersion = 2,
                forceReplay = true,
                currentVersion = 2,
            ),
        )
    }
}
