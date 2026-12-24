package com.irfan.sokha

import com.irfan.sokha.task.UnknownTaskGateway
import com.irfan.sokha.task.UnknownTaskPipeline
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeUnknownGateway : UnknownTaskGateway {
    override suspend fun understand(request: String): String = "understood"
    override suspend fun plan(request: String, understanding: String): List<String> = listOf("step1", "step2")
    override suspend fun research(request: String, step: String): String = ""
    override suspend fun execute(request: String, step: String): String {
        if (step == "step2") throw RuntimeException("boom")
        return "done $step"
    }
    override suspend fun verify(request: String, results: List<String>): Boolean = results.isNotEmpty()
}

class UnknownTaskPipelineTest {
    @Test
    fun retriesFailedStepAndKeepsAnswer() = runBlocking {
        val pipeline = UnknownTaskPipeline(FakeUnknownGateway())
        val result = pipeline.run("একটি অজানা কাজ")
        assertTrue(result.steps.size == 2)
        assertTrue(result.steps[1].attempts == 2)
    }
}