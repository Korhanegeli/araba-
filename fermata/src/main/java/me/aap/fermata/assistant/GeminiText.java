package me.aap.fermata.assistant;

import static java.nio.charset.StandardCharsets.UTF_8;

import android.os.SystemClock;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

/** Text chat with the Gemini API, using the user's key. Calls block: run off the main thread. */
public final class GeminiText {
	public static final String DEFAULT_MODEL = "gemini-flash-latest";
	private static final String BASE = "https://generativelanguage.googleapis.com/v1beta/models/";
	private static final int MAX_TURNS = 12;
	/** Asked in turn when the first is busy, slow or used up: each has room and limits of its own. */
	static final List<String> SPARE_MODELS = List.of("gemini-3.5-flash-lite", "gemini-3.1-flash-lite");
	private static final int TIMEOUT = 12_000;
	private static final long PATIENCE = 35_000;
	private final List<String[]> history = new ArrayList<>();
	private final Transport transport;
	private final LongSupplier clock;
	private final LongConsumer pause;
	/** The model that answered last goes first for a while. */
	private String lastModel;
	private long lastUntil;

	record Reply(int code, String body) {
	}

	interface Transport {
		Reply send(String key, String model, String body, int timeout) throws IOException;
	}

	public GeminiText() {
		this(GeminiText::send, SystemClock::elapsedRealtime, SystemClock::sleep);
	}

	GeminiText(Transport transport, LongSupplier clock, LongConsumer pause) {
		this.transport = transport;
		this.clock = clock;
		this.pause = pause;
	}

	/** An error with a message that can be shown or spoken to the user. */
	public static final class AiException extends IOException {
		AiException(String message) {
			super(message);
		}
	}

	public synchronized void reset() {
		history.clear();
	}

	public String ask(String key, String model, String system, String text, boolean search)
			throws IOException {
		long end = clock.getAsLong() + PATIENCE;
		List<String> models = order(model, clock.getAsLong());
		int code = 0;
		for (int round = 0; ; round++) {
			for (String m : models) {
				long left = end - clock.getAsLong();
				if (left < 2000) throw new AiException(busy(code));
				try {
					Reply reply = transport.send(key, m, body(m, system, text, search),
							(int) Math.min(TIMEOUT, left));
					if (reply.code() == 200) {
						String answer = answer(reply.body());
						remember(text, answer, m);
						return answer;
					}
					if (isKeyProblem(reply)) throw new AiException(error(403));
					code = reply.code();
				} catch (SocketTimeoutException slow) {
					code = 504;
				} catch (AiException ex) {
					throw ex;
				} catch (IOException ex) {
					throw new AiException("Yapay zekâya ulaşamadım. İnternet bağlantını kontrol eder misin?");
				}
			}
			// Every model refuses for good, or all of them are busy: only the second is worth waiting for.
			if ((code == 400) || (code == 404)) throw new AiException(error(code));
			pause.accept(1500L * (round + 1));
		}
	}

	private static String busy(int code) {
		return ((code == 0) || (code == 429) || (code >= 500)) ?
				"Google'ın yapay zekâsı şu an çok yoğun. Birazdan tekrar sor." : error(code);
	}

	/** A wrong key is also answered with 400, like a request that this one model does not understand. */
	private static boolean isKeyProblem(Reply r) {
		return (r.code() == 401) || (r.code() == 403) ||
				((r.code() == 400) && r.body().contains("API_KEY_INVALID"));
	}

	private synchronized List<String> order(String model, long now) {
		List<String> models = new ArrayList<>();
		if ((lastModel != null) && (now < lastUntil)) models.add(lastModel);
		if (!models.contains(model)) models.add(model);
		for (String m : SPARE_MODELS) if (!models.contains(m)) models.add(m);
		return models;
	}

	private synchronized String body(String model, String system, String text, boolean search)
			throws AiException {
		String body = request(system, history, text, search);
		if (!model.equals(DEFAULT_MODEL)) return body;
		try {
			// A spoken answer should come fast; the spare models hardly think anyway.
			return new JSONObject(body).put("generationConfig", new JSONObject().put("thinkingConfig",
					new JSONObject().put("thinkingLevel", "LOW"))).toString();
		} catch (JSONException ex) {
			return body;
		}
	}

	private synchronized void remember(String text, String answer, String model) {
		history.add(new String[]{text, answer});
		while (history.size() > MAX_TURNS) history.remove(0);
		lastModel = model;
		lastUntil = clock.getAsLong() + 10 * 60_000L;
	}

	private static Reply send(String key, String model, String body, int timeout) throws IOException {
		HttpURLConnection c = (HttpURLConnection)
				new URL(BASE + model + ":generateContent").openConnection();
		try {
			c.setConnectTimeout(timeout);
			c.setReadTimeout(timeout);
			c.setRequestMethod("POST");
			c.setDoOutput(true);
			c.setInstanceFollowRedirects(false);
			c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
			// The key travels in a header so that it never appears in a logged URL.
			c.setRequestProperty("x-goog-api-key", key);
			try (OutputStream out = c.getOutputStream()) {
				out.write(body.getBytes(UTF_8));
			}
			int code = c.getResponseCode();
			try (InputStream in = (code == 200) ? c.getInputStream() : c.getErrorStream()) {
				return new Reply(code, (in == null) ? "" : read(in));
			}
		} finally {
			c.disconnect();
		}
	}

	static String error(int code) {
		return switch (code) {
			case 400, 401, 403 -> "Yapay zekâ anahtarı kabul edilmedi. Ayarlardan anahtarı kontrol et.";
			case 404 -> "Seçili yapay zekâ modeli bulunamadı. Ayarlardan model adını kontrol et.";
			case 429 -> "Yapay zekâ kullanım sınırı doldu. Biraz sonra tekrar deneyelim.";
			default -> "Yapay zekâ şu an cevap veremedi (hata " + code + ").";
		};
	}

	static String request(String system, List<String[]> history, String text, boolean search)
			throws AiException {
		try {
			JSONArray contents = new JSONArray();
			for (String[] turn : history) {
				contents.put(content("user", turn[0]));
				contents.put(content("model", turn[1]));
			}
			contents.put(content("user", text));
			JSONObject request = new JSONObject()
					.put("systemInstruction", new JSONObject().put("parts", parts(system)))
					.put("contents", contents);
			// Grounding with Google Search, for questions about current things.
			if (search) {
				request.put("tools",
						new JSONArray().put(new JSONObject().put("google_search", new JSONObject())));
			}
			return request.toString();
		} catch (JSONException ex) {
			throw new AiException("İstek hazırlanamadı.");
		}
	}

	private static JSONObject content(String role, String text) throws JSONException {
		return new JSONObject().put("role", role).put("parts", parts(text));
	}

	private static JSONArray parts(String text) throws JSONException {
		return new JSONArray().put(new JSONObject().put("text", text));
	}

	static String answer(String response) throws AiException {
		try {
			JSONArray parts = new JSONObject(response).getJSONArray("candidates").getJSONObject(0)
					.getJSONObject("content").getJSONArray("parts");
			StringBuilder b = new StringBuilder();
			for (int i = 0; i < parts.length(); i++) {
				JSONObject p = parts.getJSONObject(i);
				if (!p.optBoolean("thought")) b.append(p.optString("text"));
			}
			String text = b.toString().replaceAll("[*#`_]+", "").trim();
			if (!text.isEmpty()) return text;
		} catch (JSONException ignore) {
		}
		throw new AiException("Yapay zekâdan boş cevap geldi.");
	}

	private static String read(InputStream in) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buf = new byte[8192];
		for (int n = in.read(buf); n >= 0; n = in.read(buf)) {
			out.write(buf, 0, n);
			if (out.size() > 1 << 20) throw new IOException("Response is too large");
		}
		return new String(out.toByteArray(), UTF_8);
	}
}
