package com.bitfit.meal;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.bitfit.meal.LlmClient.RecipePick;
import com.bitfit.model.FoodItem;
import com.bitfit.model.Recipe;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * the real one. sends the shortlist and the user's request to a chat model and asks for json back
 * with the recipe ids it picked. with no LLM_API_KEY set it just throws, and MealService falls back
 * to its own "top matches" order, so teammates can run the backend without a key.
 *
 * cerebras, ollama, hugging face and most others all take the same openai style chat request,
 * so switching between them is just these three settings (env var or application property):
 *   LLM_URL      bitfit.llm.url      the chat completions address, defaults to cerebras
 *   LLM_MODEL    bitfit.llm.model    the model name that provider uses
 *   LLM_API_KEY  bitfit.llm.key      the key, stays on the backend and never goes to the frontend.
 *                                    not needed for ollama since that runs on your own computer
 */
@Component
public class ChatLlmClient implements LlmClient {

    static final String DEFAULT_URL = "https://api.cerebras.ai/v1/chat/completions";
    static final String DEFAULT_MODEL = "gpt-oss-120b";

    private HttpClient http; // made on the first real call, see http()
    private final ObjectMapper json = new ObjectMapper();
    private final String url;
    private final String model;
    private final String key;

    public ChatLlmClient(@Value("${bitfit.llm.url:${LLM_URL:" + DEFAULT_URL + "}}") String url,
                         @Value("${bitfit.llm.model:${LLM_MODEL:" + DEFAULT_MODEL + "}}") String model,
                         @Value("${bitfit.llm.key:${LLM_API_KEY:}}") String key) {
        this.url = url;
        this.model = model;
        this.key = key == null ? null : key.strip(); // a pasted key or secret can come with a newline on the end
    }

    @Override
    public List<RecipePick> pickRecipes(String userRequest, List<Recipe> shortlist, int count) {
        boolean hasKey = key != null && !key.isBlank();
        if (!hasKey && !isLocal(url)) {
            throw new IllegalStateException("No API key for " + url + ", set LLM_API_KEY");
        }
        try {
            String body = json.writeValueAsString(Map.of(
                    "model", model,
                    "temperature", 0.2,   // low so it doesn't get too creative
                    "max_tokens", 1000,   // gpt-oss thinks before it answers and that counts too, 300 got cut off
                    "messages", List.of(
                            Map.of("role", "system", "content", systemPrompt(count)),
                            Map.of("role", "user", "content", userPrompt(userRequest, shortlist)))));

            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body));
            if (hasKey) {
                request.header("Authorization", "Bearer " + key);
            }

            HttpResponse<String> response = http().send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                // the start of the body says why (wrong model name, out of credits...), the key is never in it
                String why = response.body() == null ? "" : response.body();
                throw new IllegalStateException(url + " returned " + response.statusCode() + ": "
                        + why.substring(0, Math.min(200, why.length())));
            }
            String content = json.readTree(response.body()).path("choices").path(0).path("message").path("content").asText();
            return parsePicks(content);
        } catch (IOException e) {
            throw new IllegalStateException("Couldn't reach " + url, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting on " + url, e);
        }
    }

    // only made when a request actually goes out, so tests and a missing key never open a connection
    private synchronized HttpClient http() {
        if (http == null) {
            http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
        }
        return http;
    }

    // ollama and anything else on this computer doesn't need a key
    static boolean isLocal(String url) {
        String host = URI.create(url).getHost();
        return "localhost".equals(host) || "127.0.0.1".equals(host);
    }

    static String systemPrompt(int count) {
        return "You help pick meals for a fitness app. Pick the " + count + " recipes from the list that best "
                + "match what the user asked for. Only use ids from the list. Reply with JSON only, no other text, "
                + "like {\"picks\":[{\"id\":\"r001\",\"reason\":\"one short sentence\"}]}";
    }

    // one line per recipe so the prompt stays small: id | name | tags | calories per serving | ingredients
    static String userPrompt(String userRequest, List<Recipe> shortlist) {
        StringBuilder prompt = new StringBuilder("Recipes:\n");
        for (Recipe recipe : shortlist) {
            prompt.append(recipe.getRecipeId()).append(" | ")
                  .append(recipe.getName()).append(" | ")
                  .append(String.join(", ", recipe.getTags())).append(" | ")
                  .append(recipe.calculateNutritionPerServing().calories()).append(" cal | ")
                  .append(String.join(", ", recipe.getIngredients().stream().map(FoodItem::getName).toList())).append('\n');
        }
        String asked = userRequest == null || userRequest.isBlank() ? "anything healthy" : userRequest;
        return prompt.append("\nThe user wants: ").append(asked).toString();
    }

    /**
     * reads the model's reply. small models like to add extra text around the json, so this grabs
     * everything from the first { to the last }. also accepts plain ids like {"picks":["r001"]}.
     * MealService still double checks every id, this just gets them out of the text
     */
    List<RecipePick> parsePicks(String content) throws IOException {
        int start = content == null ? -1 : content.indexOf('{');
        int end = content == null ? -1 : content.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalStateException("Model didn't reply with JSON");
        }
        JsonNode picks = json.readTree(content.substring(start, end + 1)).path("picks");
        List<RecipePick> result = new ArrayList<>();
        for (JsonNode pick : picks) {
            if (pick.isTextual()) {
                result.add(new RecipePick(pick.asText(), null));
            } else if (pick.hasNonNull("id")) {
                String reason = pick.hasNonNull("reason") ? pick.get("reason").asText() : null;
                result.add(new RecipePick(pick.get("id").asText(), reason));
            }
        }
        return result;
    }
}
