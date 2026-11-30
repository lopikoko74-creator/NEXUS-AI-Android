package ai.nexus.mobile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NexusFailureExplainerTest {
    @Test
    fun modelNotLoadedExplainsCurrentLimitationWithoutInventingFailure() {
        val result = NexusFailureExplainer.explain(NexusFailureKind.MODEL_NOT_LOADED)

        assertEquals("Модель ещё не загружена", result.title)
        assertTrue(result.whatHappened.contains("не загружена"))
        assertTrue(result.canRetry)
        assertTrue(result.possibleCauses.isNotEmpty())
        assertNull(result.technicalCode)
    }

    @Test
    fun verifiedRuntimeDetailIsIncludedButBounded() {
        val detail = "Native loader returned error"
        val result = NexusFailureExplainer.explain(
            NexusFailureKind.MODEL_LOAD_FAILED,
            technicalCode = "MODEL_E_LOAD",
            verifiedDetail = detail
        )

        assertTrue(result.whatHappened.contains(detail))
        assertEquals("MODEL_E_LOAD", result.technicalCode)
    }

    @Test
    fun unknownFailureDoesNotClaimToKnowItsCause() {
        val result = NexusFailureExplainer.explain(NexusFailureKind.UNKNOWN)

        assertTrue(result.whatHappened.contains("не могу достоверно определить причину"))
        assertTrue(result.possibleCauses.single().contains("не определена"))
    }

    @Test
    fun onlyResolvedIncidentWithCorrectionAndVerifiedFixCanEnterTrainingSet() {
        val accepted = NexusLearningGate.createExample(
            status = NexusIncidentStatus.RESOLVED,
            failureKind = NexusFailureKind.COMMAND_NOT_UNDERSTOOD,
            userCorrection = "  Открыть Telegram  ",
            verifiedResolution = "  Запущено нужное приложение  ",
            verifiedAtEpochMs = 1234L
        )

        assertNotNull(accepted)
        assertEquals("Открыть Telegram", accepted?.userCorrection)
        assertEquals("Запущено нужное приложение", accepted?.verifiedResolution)
        assertEquals(1234L, accepted?.verifiedAtEpochMs)
    }

    @Test
    fun detectedOrExplainedIncidentCannotEnterTrainingSet() {
        listOf(NexusIncidentStatus.DETECTED, NexusIncidentStatus.EXPLAINED, NexusIncidentStatus.UNRESOLVED)
            .forEach { status ->
                assertNull(
                    NexusLearningGate.createExample(
                        status = status,
                        failureKind = NexusFailureKind.UNKNOWN,
                        userCorrection = "Исправить",
                        verifiedResolution = "Проверено",
                        verifiedAtEpochMs = 1234L
                    )
                )
            }
    }

    @Test
    fun blankCorrectionOrResolutionCannotEnterTrainingSet() {
        val missingCorrection = NexusLearningGate.createExample(
            NexusIncidentStatus.RESOLVED, NexusFailureKind.UNKNOWN, " ", "Исправлено", 1L
        )
        val missingResolution = NexusLearningGate.createExample(
            NexusIncidentStatus.RESOLVED, NexusFailureKind.UNKNOWN, "Исправить", " ", 1L
        )

        assertNull(missingCorrection)
        assertNull(missingResolution)
    }

    @Test
    fun nonRetryableActionIsClearlyMarked() {
        val result = NexusFailureExplainer.explain(NexusFailureKind.ACTION_NOT_SUPPORTED)

        assertFalse(result.canRetry)
        assertTrue(result.whatHappened.contains("не буду делать вид"))
    }
}
