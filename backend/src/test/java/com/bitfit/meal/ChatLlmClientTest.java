package com.bitfit.meal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.bitfit.meal.LlmClient.RecipePick;
import com.bitfit.model.FoodItem;
import com.bitfit.model.Recipe;

// only tests the parts that don't need the internet: reading the reply, building the prompt, the key check
public class ChatLlmClientTest {

    private final ChatLlmClient client = new ChatLlmClient(ChatLlmClient.DEFAULT_URL, "test-model", "test-key");

    @Test
    void readsPicksWithReasons() throws IOException {
        List<RecipePick> picks = client.parsePicks("{\"picks\":[{\"id\":\"r004\",\"reason\":\"high protein\"},{\"id\":\"r008\"}]}");

        assertEquals(List.of(new RecipePick("r004", "high protein"), new RecipePick("r008", null)), picks);
    }

    @Test
    void ignoresExtraTextAroundTheJson() throws IOException {
        List<RecipePick> picks = client.parsePicks("Sure! Here you go:\n```json\n{\"picks\":[\"r001\",\"r002\"]}\n```");

        assertEquals(List.of(new RecipePick("r001", null), new RecipePick("r002", null)), picks);
    }

    @Test
    void replyWithoutJsonThrows() {
        assertThrows(IllegalStateException.class, () -> client.parsePicks("I think you should eat salmon."));
    }

    @Test
    void missingKeyThrowsSoTheServiceFallsBack() {
        ChatLlmClient noKey = new ChatLlmClient(ChatLlmClient.DEFAULT_URL, "test-model", "");

        assertThrows(IllegalStateException.class, () -> noKey.pickRecipes("anything", List.of(), 3));
    }

    @Test
    void onlyLocalAddressesSkipTheKey() {
        assertTrue(ChatLlmClient.isLocal("http://localhost:11434/v1/chat/completions"));
        assertTrue(ChatLlmClient.isLocal("http://127.0.0.1:11434/v1/chat/completions"));
        assertFalse(ChatLlmClient.isLocal(ChatLlmClient.DEFAULT_URL));
        assertFalse(ChatLlmClient.isLocal("https://localhost.evil.com/v1/chat/completions"));
    }

    @Test
    void promptListsEveryRecipeAndTheRequest() {
        Recipe salmon = new Recipe("r008", null, "Baked Salmon", "dinner", 1,
                List.of(new FoodItem("Salmon", 170, "g", 354, 34, 0, 22.1), new FoodItem("Lemon juice", 15, "g", 3, 0.1, 1, 0)),
                List.of("gluten-free"));

        String prompt = ChatLlmClient.userPrompt("high protein", List.of(salmon));

        assertTrue(prompt.contains("r008 | Baked Salmon | gluten-free | 357 cal | Salmon, Lemon juice"), prompt);
        assertTrue(prompt.endsWith("The user wants: high protein"));
    }
}
