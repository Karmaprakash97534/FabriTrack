package in.fabritrack.service;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class EnquiryAssistantServiceTest {
    private final EnquiryAssistantService assistant = new EnquiryAssistantService();

    @Test
    void extractsBasicFabricationDetailsAndRecognizesProvidedDimensions() {
        EnquiryAssistantService.Draft draft = assistant.createDraft(
            "Need 25 units stainless steel railing in Hyderabad, 1200 mm height, by 20 days");

        assertEquals("Metal / steel fabrication", draft.category());
        assertEquals("Stainless steel", draft.material());
        assertEquals("Hyderabad", draft.location());
        assertEquals("25", draft.quantity());
        assertFalse(draft.missingDetails().contains("Dimensions / drawing"));
        assertEquals("RULE_BASED_FALLBACK", draft.provider());
    }

    @Test
    void asksForCoreDetailsWhenDescriptionIsVague() {
        EnquiryAssistantService.Draft draft = assistant.createDraft("Need fabrication work");

        assertTrue(draft.missingDetails().containsAll(
            List.of("Material / grade", "Delivery or installation location", "Quantity", "Dimensions / drawing")));
        assertFalse(draft.suggestedQuestions().isEmpty());
    }

    @Test
    void summaryIsBoundedAndNullSafe() {
        assertEquals("", assistant.createDraft(null).summary());
        String longText = "x".repeat(300);
        assertEquals(240, assistant.createDraft(longText).summary().length());
    }
}
