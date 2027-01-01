package com.sarim.jiotvplus.mobile

import com.sarim.jiotvplus.mobile.core.network.UnconfiguredApiTransport
import com.sarim.jiotvplus.mobile.core.storage.InMemoryTokenStore
import com.sarim.jiotvplus.mobile.core.storage.StoredSession
import com.sarim.jiotvplus.mobile.feature.auth.AuthFailure
import com.sarim.jiotvplus.mobile.feature.auth.AuthState
import com.sarim.jiotvplus.mobile.feature.auth.DefaultAuthRepository
import com.sarim.jiotvplus.mobile.feature.auth.OtpRequestResult
import com.sarim.jiotvplus.mobile.feature.auth.OtpVerificationResult
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthRepositoryTest {

    @Test
    fun phoneNormalizationAndMasking_workFor10And12Digits() {
        val repo = DefaultAuthRepository(UnconfiguredApiTransport(), InMemoryTokenStore())
        assertEquals("9876543210", repo.normalizePhone("98765 43210"))
        assertEquals("9876543210", repo.normalizePhone("+91-9876543210"))
        assertNull(repo.normalizePhone("12345"))
        assertEquals("••••••3210", repo.maskPhone("9876543210"))
    }

    @Test
    fun requestOtp_rejectsInvalidInputAndUnconfiguredService() = runTest {
        val repo = DefaultAuthRepository(UnconfiguredApiTransport(), InMemoryTokenStore())
        assertEquals(OtpRequestResult.Rejected(AuthFailure.INVALID_INPUT), repo.requestOtp("123"))
        assertEquals(OtpRequestResult.Rejected(AuthFailure.SERVICE_UNAVAILABLE), repo.requestOtp("9876543210"))
        assertEquals(OtpVerificationResult.Rejected(AuthFailure.INVALID_INPUT), repo.verifyOtp("9876543210", "ab"))
    }

    @Test
    fun currentState_handlesExpiryAndSignOut() = runTest {
        val store = InMemoryTokenStore(
            StoredSession(
                accessToken = "tok",
                refreshToken = "ref",
                displayLabel = "Demo",
                expiresAtEpochMillis = 1_000L
            )
        )
        val repo = DefaultAuthRepository(UnconfiguredApiTransport(), store, clock = { 2_000L })
        assertEquals(AuthState.RecoverableFailure(AuthFailure.SESSION_EXPIRED), repo.currentState())

        repo.signOut()
        assertEquals(AuthState.SignedOut, repo.currentState())
        assertNull(store.readSession())
    }
}
