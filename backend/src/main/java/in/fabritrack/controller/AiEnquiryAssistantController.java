package in.fabritrack.controller;

import in.fabritrack.service.EnquiryAssistantService;
import in.fabritrack.service.EnquiryAssistantService.Draft;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AiEnquiryAssistantController {
    private final EnquiryAssistantService assistant;

    public AiEnquiryAssistantController(EnquiryAssistantService assistant) {
        this.assistant = assistant;
    }

    public record EnquiryDraftRequest(
        @NotBlank @Size(max = 2000) String description
    ) {}

    @PostMapping("/api/ai/enquiry-draft")
    public Draft createDraft(@Valid @RequestBody EnquiryDraftRequest request) {
        return assistant.createDraft(request.description());
    }
}
