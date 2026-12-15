package com.ayyoub.fuzzycoach.explain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.Order;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

class ExplanationServiceTests {

    private static final ExplainRequest REQUEST = new ExplainRequest(
            "Kylian Mbappé",
            54.3,
            List.of(
                    new CharacteristicInput(
                            "finition", 96.25, Map.of("faible", 0.0, "moyen", 0.0, "fort", 1.0)),
                    new CharacteristicInput(
                            "physique", 33.14, Map.of("faible", 0.67, "moyen", 0.33, "fort", 0.0)),
                    new CharacteristicInput(
                            "dribble", 45.31, Map.of("faible", 0.19, "moyen", 0.81, "fort", 0.0))),
            List.of(
                    new RuleInput("finition", "fort", 1.0),
                    new RuleInput("physique", "faible", 0.67),
                    new RuleInput("dribble", "moyen", 0.81)));

    @Test
    void fallsBackToRulesWhenOllamaIsUnavailable() {
        ExplanationService service = service(prompt -> {
            throw new LanguageModelException("connexion refusée");
        });

        ExplainResponse response = service.explain(REQUEST);

        assertEquals("regles", response.source());
        assertTrue(response.explanation().contains("Score global de Kylian Mbappé"));
        assertTrue(response.explanation().contains("54,3/100"));
        assertTrue(response.explanation().contains("Points forts"));
        assertTrue(response.explanation().contains("finition"));
        assertTrue(response.explanation().contains("Points faibles"));
        assertTrue(response.explanation().contains("physique"));
        assertTrue(response.explanation().contains("Conseil"));
        assertTrue(response.explanation().contains("Règle la plus activée"));
        assertTrue(sentenceCount(response.explanation()) <= 5);
    }

    @Test
    void fallsBackToRulesWhenTheModelAnswersNothing() {
        ExplanationService service = service(prompt -> "   ");

        ExplainResponse response = service.explain(REQUEST);

        assertEquals("regles", response.source());
        assertFalse(response.explanation().isBlank());
    }

    @Test
    void usesTheLlmAnswerWhenAvailable() {
        ExplanationService service =
                service(prompt -> "  Mbappé est efficace. Travaillez les duels.  ");

        ExplainResponse response = service.explain(REQUEST);

        assertEquals("local", response.source());
        assertEquals("Mbappé est efficace. Travaillez les duels.", response.explanation());
    }

    @Test
    void truncatesLongLlmAnswersToFiveSentences() {
        ExplanationService service = service(prompt -> "Un. Deux. Trois. Quatre. Cinq. Six. Sept.");

        ExplainResponse response = service.explain(REQUEST);

        assertEquals("local", response.source());
        assertEquals("Un. Deux. Trois. Quatre. Cinq.", response.explanation());
        assertEquals(5, sentenceCount(response.explanation()));
    }

    @Test
    void prefersCloudBeforeLocalEvenWhenListedLast() {
        CloudStub cloud = new CloudStub(true, "Réponse cloud.");
        LocalStub local = new LocalStub("Réponse locale.");

        ExplainResponse response = new ExplanationService(List.of(local, cloud)).explain(REQUEST);

        assertEquals("cloud", response.source());
        assertEquals("Réponse cloud.", response.explanation());
        assertEquals(1, cloud.calls.get());
    }

    @Test
    void fallsBackToLocalWhenCloudFails() {
        CloudStub cloud = new CloudStub(true, null);
        LocalStub local = new LocalStub("Réponse locale.");

        ExplainResponse response = new ExplanationService(List.of(cloud, local)).explain(REQUEST);

        assertEquals("local", response.source());
        assertEquals("Réponse locale.", response.explanation());
        assertEquals(1, cloud.calls.get());
    }

    @Test
    void skipsTheCloudProviderWhenItIsNotConfigured() {
        CloudStub cloud = new CloudStub(false, "Réponse cloud.");
        LocalStub local = new LocalStub("Réponse locale.");

        ExplainResponse response = new ExplanationService(List.of(cloud, local)).explain(REQUEST);

        assertEquals("local", response.source());
        assertEquals(0, cloud.calls.get(), "aucun appel cloud sans clé API");
    }

    @Test
    void fallsBackToRulesWhenEveryProviderFails() {
        CloudStub cloud = new CloudStub(true, null);
        LocalStub local = new LocalStub(null);

        ExplainResponse response = new ExplanationService(List.of(cloud, local)).explain(REQUEST);

        assertEquals("regles", response.source());
        assertTrue(response.explanation().contains("Score global"));
    }

    @Test
    void prefersStrongTermWhenSeveralRulesHaveTheSameDegree() {
        ExplainRequest request = new ExplainRequest(
                "Test",
                50.0,
                List.of(
                        new CharacteristicInput("vitesse", 50.0, Map.of("moyen", 1.0)),
                        new CharacteristicInput("finition", 90.0, Map.of("fort", 1.0))),
                List.of(
                        new RuleInput("vitesse", "moyen", 1.0),
                        new RuleInput("finition", "fort", 1.0)));
        ExplanationService service = service(prompt -> {
            throw new LanguageModelException("hors ligne");
        });

        ExplainResponse response = service.explain(request);

        assertTrue(response.explanation().contains("Règle la plus activée : finition"));
    }

    @Test
    void sendsAPromptThatForbidsInventionsAndScoreChanges() {
        AtomicReference<String> captured = new AtomicReference<>();
        ExplanationService service = service(prompt -> {
            captured.set(prompt);
            return "Réponse.";
        });

        service.explain(REQUEST);

        String prompt = captured.get();
        assertNotNull(prompt);
        assertTrue(prompt.contains("Kylian Mbappé"));
        assertTrue(prompt.contains("54,3/100"));
        assertTrue(prompt.contains("n'invente aucune statistique"));
        assertTrue(prompt.contains("Ne modifie pas le score"));
        assertTrue(prompt.contains("5 phrases maximum"));
        assertTrue(prompt.contains("en français"));
        assertTrue(prompt.contains("finition"));
        assertTrue(prompt.contains("score_striker"));
    }

    @Test
    void rejectsMissingOrOutOfRangeScore() {
        ExplanationService service = service(prompt -> "Réponse.");

        assertThrows(
                IllegalArgumentException.class,
                () -> service.explain(new ExplainRequest("Kylian", null, List.of(), List.of())));
        assertThrows(
                IllegalArgumentException.class,
                () -> service.explain(new ExplainRequest("Kylian", 120.0, List.of(), List.of())));
        assertThrows(
                IllegalArgumentException.class,
                () -> service.explain(new ExplainRequest("Kylian", -1.0, List.of(), List.of())));
    }

    private static ExplanationService service(LanguageModel model) {
        return new ExplanationService(List.of(model));
    }

    private static int sentenceCount(String text) {
        return text.split("(?<=[.!?])\\s+").length;
    }

    @Order(1)
    private static final class CloudStub implements LanguageModel {

        private final boolean configured;

        private final String answer;

        private final AtomicInteger calls = new AtomicInteger();

        private CloudStub(boolean configured, String answer) {
            this.configured = configured;
            this.answer = answer;
        }

        @Override
        public String source() {
            return "cloud";
        }

        @Override
        public boolean configured() {
            return configured;
        }

        @Override
        public String generate(String prompt) {
            calls.incrementAndGet();

            if (answer == null) {
                throw new LanguageModelException("cloud hors ligne");
            }

            return answer;
        }
    }

    @Order(2)
    private static final class LocalStub implements LanguageModel {

        private final String answer;

        private LocalStub(String answer) {
            this.answer = answer;
        }

        @Override
        public String source() {
            return "local";
        }

        @Override
        public String generate(String prompt) {
            if (answer == null) {
                throw new LanguageModelException("ollama hors ligne");
            }

            return answer;
        }
    }
}
