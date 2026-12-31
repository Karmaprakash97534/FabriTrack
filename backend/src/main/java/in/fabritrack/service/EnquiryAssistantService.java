package in.fabritrack.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * Safe first-stage enquiry assistant. This deterministic provider is deliberately
 * transparent; a hosted LLM provider can be added behind this service contract
 * without changing the API or exposing provider credentials to the browser.
 */
@Service
public class EnquiryAssistantService {
    private static final Pattern CITY = Pattern.compile(
        "\\b(?:in|at|near)\\s+([A-Za-z][A-Za-z .'-]{1,45}?)(?=[,.;!?]|\\s+(?:for|with|using|made|required|needed)|$)",
        Pattern.CASE_INSENSITIVE);
    private static final Pattern QUANTITY = Pattern.compile(
        "\\b(\\d{1,6})\\s*(?:units?|pieces?|pcs|sets?|nos?)\\b", Pattern.CASE_INSENSITIVE);

    public record Draft(
        String summary,
        String category,
        String material,
        String location,
        String quantity,
        List<String> missingDetails,
        List<String> suggestedQuestions,
        String provider
    ) {}

    public Draft createDraft(String description) {
        String text = description == null ? "" : description.trim();
        String lower = text.toLowerCase(Locale.ROOT);
        String category = categoryFor(lower);
        String material = materialFor(lower);
        String location = find(CITY, text, 1);
        String quantity = find(QUANTITY, lower, 1);

        List<String> missing = new ArrayList<>();
        List<String> questions = new ArrayList<>();
        if (material == null) {
            missing.add("Material / grade");
            questions.add("Which material and grade do you require (for example, MS, SS304 or aluminium)?");
        }
        if (location == null) {
            missing.add("Delivery or installation location");
            questions.add("Which city and site location should the workshop serve?");
        }
        if (quantity == null) {
            missing.add("Quantity");
            questions.add("How many units or pieces are required?");
        }
        if (!lower.matches("(?s).*\\b(?:mm|cm|metre|meter|feet|ft|inch|\\d+\\s*x\\s*\\d+).*")) {
            missing.add("Dimensions / drawing");
            questions.add("Can you share dimensions or a technical drawing?");
        }
        if (!lower.matches("(?s).*\\b(?:by|within|days?|weeks?|months?|date|urgent)\\b.*")) {
            missing.add("Required timeline");
            questions.add("When do you need the fabrication completed?");
        }

        String summary = text.length() > 240 ? text.substring(0, 237) + "..." : text;
        return new Draft(summary, category, material, location, quantity,
            List.copyOf(missing), List.copyOf(questions), "RULE_BASED_FALLBACK");
    }

    private static String categoryFor(String text) {
        if (text.contains("stainless") || text.contains("steel") || text.contains("ms ") || text.contains("metal")) return "Metal / steel fabrication";
        if (text.contains("aluminium") || text.contains("aluminum")) return "Aluminium fabrication";
        if (text.contains("weld")) return "Welding";
        if (text.contains("window") || text.contains("door")) return "Doors / windows";
        if (text.contains("furniture")) return "Commercial furniture";
        return "General fabrication";
    }

    private static String materialFor(String text) {
        if (text.contains("ss304")) return "SS304";
        if (text.contains("ss316")) return "SS316";
        if (text.contains("stainless steel")) return "Stainless steel";
        if (text.contains("aluminium") || text.contains("aluminum")) return "Aluminium";
        if (text.contains("mild steel") || text.contains(" ms ")) return "Mild steel";
        if (text.contains("steel")) return "Steel (grade not specified)";
        return null;
    }

    private static String find(Pattern pattern, String text, int group) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(group).trim() : null;
    }
}
