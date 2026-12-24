package com.irfan.sokha

import com.irfan.sokha.agent.Agent
import com.irfan.sokha.agent.AgentGateway
import com.irfan.sokha.agent.AgentOrchestrator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeGateway : AgentGateway {
    override suspend fun chooseAgents(task: String, candidates: List<Agent>): List<String> =
        candidates.take(3).map { it.id }

    override suspend fun runAgent(agent: Agent, task: String, sharedContext: String): String {
        if (agent.id == "ag_0002") throw RuntimeException("boom")
        return "উত্তর ${agent.nameBn}"
    }

    override suspend fun merge(task: String, runs: List<com.irfan.sokha.agent.AgentRun>): String =
        "FINAL " + runs.filter { it.success }.joinToString { it.output }
}

class AgentOrchestratorTest {
    @Test
    fun mergesResultsAndSurvivesFailure() = runBlocking {
        val orch = AgentOrchestrator(FakeGateway())
        val result = orch.run("একটি প্ল্যান বানাও")
        assertTrue(result.finalAnswer.startsWith("FINAL"))
        assertTrue(result.runs.size >= 2)
        assertTrue(result.missing.isNotEmpty())
        assertTrue(result.finalAnswer.contains("উত্তর"))
    }

    @Test
    fun singleAgentModeWorks() = runBlocking {
        val orch = AgentOrchestrator(FakeGateway())
        val result = orch.run("কাজ", singleAgentName = "ag_0001")
        assertTrue(result.agents.size == 1)
        assertTrue(result.finalAnswer.contains("উত্তর") || result.finalAnswer.startsWith("FINAL"))
    }
}