package com.jarvis.os.services.orchestration

import com.jarvis.os.engine.actions.ActionRiskTier
import com.jarvis.os.modules.automation.AutomationRule
import com.jarvis.os.modules.automation.AutomationRuleEngine
import com.jarvis.os.modules.automation.AutomationRunOutcome
import com.jarvis.os.modules.bridge.BridgeCommandGuard
import com.jarvis.os.modules.bridge.BridgeDecision
import com.jarvis.os.modules.bridge.BridgeMessage
import com.jarvis.os.modules.study.KnowledgeStudyEngine
import com.jarvis.os.modules.study.StudyCard
import com.jarvis.os.modules.voice.RoutedVoiceCommand
import com.jarvis.os.modules.voice.VoiceCommandRouter

class AppServicesCoordinator(
    val studyEngine: KnowledgeStudyEngine = KnowledgeStudyEngine(),
    val automationEngine: AutomationRuleEngine = AutomationRuleEngine()
) {
    fun seedDefaultStudyCards() {
        studyEngine.addOrUpdateCard(
            id = "card_sec_1",
            topic = "Security",
            prompt = "Why does AuditChain use previous entry hashes?",
            answer = "To detect tampering or deletion across sequential audit events."
        )
        studyEngine.addOrUpdateCard(
            id = "card_ai_1",
            topic = "AI Core",
            prompt = "What happens if available RAM is below model requirement?",
            answer = "ModelRegistry blocks loading with MODEL_LOW_RAM."
        )
    }

    fun dueStudyCards(limit: Int = 5): List<StudyCard> = studyEngine.dueForReview(limit)

    fun routeVoice(transcript: String): RoutedVoiceCommand = VoiceCommandRouter.route(transcript)

    fun dispatchBridge(
        deviceId: String,
        command: String,
        pairedTrusted: Boolean,
        riskTier: ActionRiskTier = ActionRiskTier.LOW
    ): BridgeDecision = BridgeCommandGuard.evaluate(
        BridgeMessage(
            deviceId = deviceId,
            command = command,
            riskTier = riskTier,
            pairedTrusted = pairedTrusted
        )
    )

    fun registerAutomationRule(rule: AutomationRule): Boolean = automationEngine.registerRule(rule)

    fun triggerAutomation(event: String, accessLevel: Int): List<AutomationRunOutcome> =
        automationEngine.evaluateTrigger(eventName = event, accessLevel = accessLevel)
}
