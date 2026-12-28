package me.aap.fermata.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** What the assistant does when Google is busy (error 503 on the owner's phone, 28 Dec 2026). */
@RunWith(RobolectricTestRunner.class)
@Config(manifest = Config.NONE, sdk = 28, application = android.app.Application.class)
public class GeminiChatTest {
	private static final String FLASH = GeminiText.DEFAULT_MODEL;
	private final List<String> asked = new ArrayList<>();
	private final Map<String, Object> answers = new HashMap<>();
	private final Map<String, String> bodies = new HashMap<>();
	private long now;
	private final GeminiText chat = new GeminiText((key, model, body, timeout) -> {
		asked.add(model);
		bodies.put(model, body);
		now += 1000;
		Object a = answers.getOrDefault(model, 503);
		if (a instanceof java.io.IOException ex) throw ex;
		if (a instanceof Integer code) return new GeminiText.Reply(code, "{}");
		return (a instanceof GeminiText.Reply r) ? r : answer((String) a);
	}, () -> now, time -> now += time);

	private static GeminiText.Reply answer(String text) {
		try {
			return new GeminiText.Reply(200, new JSONObject().put("candidates", new JSONArray().put(new JSONObject().put("content",
				new JSONObject().put("parts", new JSONArray().put(new JSONObject().put("text", text)))))).toString());
		} catch (org.json.JSONException ex) {
			throw new AssertionError(ex);
		}
	}

	private String ask() throws Exception {
		return chat.ask("key", FLASH, "system", "Merhaba", false);
	}

	private String error() {
		return assertThrows(GeminiText.AiException.class, this::ask).getMessage();
	}

	@Test
	public void asksTheNextModelWhenTheFirstIsBusy() throws Exception {
		answers.put(GeminiText.SPARE_MODELS.get(0), "Buradayım.");
		assertEquals("Buradayım.", ask());
		assertEquals(List.of(FLASH, GeminiText.SPARE_MODELS.get(0)), asked);
	}

	@Test
	public void beginsWithTheModelThatAnsweredLast() throws Exception {
		String spare = GeminiText.SPARE_MODELS.get(0);
		answers.put(spare, "Buradayım.");
		ask();
		asked.clear();
		ask();
		assertEquals(List.of(spare), asked);
		// Later the better model gets its chance again.
		now += 11 * 60_000L;
		asked.clear();
		ask();
		assertEquals(FLASH, asked.get(0));
	}

	@Test
	public void triesAgainForAWhileAndThenSaysThatGoogleIsBusy() {
		long start = now;
		assertTrue(error().contains("yoğun"));
		assertTrue(asked.size() > 1 + GeminiText.SPARE_MODELS.size());
		assertTrue((now - start) <= 40_000);
	}

	@Test
	public void aSlowModelIsLeftForTheNextOne() throws Exception {
		answers.put(FLASH, new SocketTimeoutException());
		answers.put(GeminiText.SPARE_MODELS.get(0), 429);
		answers.put(GeminiText.SPARE_MODELS.get(1), "Buradayım.");
		assertEquals("Buradayım.", ask());
	}

	@Test
	public void aWrongKeyOrNoInternetIsSaidAtOnce() {
		answers.put(FLASH, new GeminiText.Reply(400, "{\"error\":{\"details\":[{\"reason\":\"API_KEY_INVALID\"}]}}"));
		assertTrue(error().contains("anahtar"));
		answers.put(FLASH, 403);
		assertTrue(error().contains("anahtar"));
		answers.put(FLASH, new UnknownHostException());
		assertTrue(error().contains("İnternet"));
		assertEquals(List.of(FLASH, FLASH, FLASH), asked);
	}

	@Test
	public void aModelThatRefusesTheRequestIsNoWrongKey() throws Exception {
		answers.put(FLASH, 400);
		answers.put(GeminiText.SPARE_MODELS.get(0), "Buradayım.");
		assertEquals("Buradayım.", ask());
		assertTrue(bodies.get(FLASH).contains("thinkingLevel"));
		assertFalse(bodies.get(GeminiText.SPARE_MODELS.get(0)).contains("thinkingLevel"));
	}
}
