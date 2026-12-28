package me.aap.fermata.route;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** The name of a place as it was spoken, and the address the map app understands. */
public final class Destination {
	private static final Locale TR = Locale.forLanguageTag("tr");
	/** Words that say what kind of place it is; they alone do not make two places the same. */
	private static final Set<String> KINDS = Set.of("cadde", "caddesi", "sokak", "sokagi", "mahalle",
			"mahallesi", "bulvar", "bulvari", "hastane", "hastanesi", "devlet", "avm", "market", "ilcesi",
			"merkez", "merkezi", "otel", "oteli", "okul", "okulu", "universitesi", "turkiye", "istasyonu",
			"park", "parki", "ve", "ile");
	/** A route further than this is more likely a wrong place with the same name. */
	public static final double FAR_KM = 350;

	private Destination() {
	}

	/**
	 * What a place may be called without the Turkish ending of "to": "ankaraya" is "ankara", "mamak
	 * devlet hastanesine" is "mamak devlet hastanesi". Some endings have two readings ("kızılaya"), so
	 * all of them are returned, the likelier first and the spoken words last.
	 */
	@NonNull
	public static List<String> names(@NonNull String spoken) {
		String t = spoken.trim().replaceAll("\\s+", " ").replaceAll("['’`][a-zçğıöşü]{1,5}$", "");
		Set<String> names = new LinkedHashSet<>();
		if (!t.equals(spoken.trim().replaceAll("\\s+", " "))) {
			// The recognizer marked the ending itself.
			names.add(t);
			return new ArrayList<>(names);
		}
		int n = t.length();
		int word = n - t.lastIndexOf(' ') - 1;
		if (word > 3) {
			String last2 = t.substring(n - 2).toLowerCase(TR);
			char third = Character.toLowerCase(t.charAt(n - 3));
			boolean vowelBefore = "aeıioöuü".indexOf(third) >= 0;
			if (vowelBefore && (last2.equals("na") || last2.equals("ne")) && ("ıiuü".indexOf(third) >= 0)) {
				names.add(t.substring(0, n - 2)); // hastanesi-ne, havalimanı-na
			} else if (vowelBefore && (last2.equals("ya") || last2.equals("ye"))) {
				names.add(t.substring(0, n - 2)); // ankara-ya
				names.add(t.substring(0, n - 1)); // kızılay-a
			} else if ((last2.charAt(1) == 'a' || last2.charAt(1) == 'e') &&
					("aeıioöuü".indexOf(last2.charAt(0)) < 0)) {
				names.add(t.substring(0, n - 1)); // mamak-a
			}
		}
		names.add(t);
		return new ArrayList<>(names);
	}

	/** Turn by turn guidance to a point. */
	@NonNull
	public static String uri(double latitude, double longitude) {
		return String.format(Locale.US, "google.navigation:q=%.6f,%.6f&mode=d", latitude, longitude);
	}

	/** The map app searches for the words itself and starts the guidance. */
	@NonNull
	public static String uri(@NonNull String words) {
		try {
			return "google.navigation:q=" + URLEncoder.encode(words.trim(), "UTF-8") + "&mode=d";
		} catch (UnsupportedEncodingException ex) {
			throw new IllegalStateException(ex);
		}
	}

	/**
	 * What stands in the list for a found address: its name, and the rest of the address.
	 *
	 * @param feature the name of the place; often only a house number or a code
	 */
	@NonNull
	static String[] title(@Nullable String feature, @NonNull String line) {
		String all = line.replaceAll(",? *(?:Türkiye|Turkey)$", "").trim();
		String name = (feature == null) ? "" : feature.trim();
		if (!name.matches(".*\\p{L}{3}.*") || name.contains("+")) name = "";
		int comma = all.indexOf(',');
		if (name.isEmpty()) name = (comma > 0) ? all.substring(0, comma).trim() : all;
		String rest = all.startsWith(name) ? all.substring(name.length()).replaceAll("^[ ,]+", "") : all;
		return new String[]{name, rest};
	}

	/** Whether an address that was found really is the place that was asked for. */
	public static boolean matches(@NonNull String asked, @NonNull String found) {
		String in = ' ' + fold(found) + ' ';
		int all = 0;
		int hit = 0;
		for (String w : fold(asked).split(" ")) {
			if ((w.length() < 2) || KINDS.contains(w)) continue;
			all++;
			if (in.contains(' ' + w + ' ') || ((w.length() > 4) && in.contains(' ' + w))) hit++;
		}
		return (all > 0) && (hit == all);
	}

	/** Lower case without the Turkish marks, words separated by one space. */
	@NonNull
	public static String fold(@NonNull String text) {
		String t = text.toLowerCase(TR).replace('ı', 'i');
		t = Normalizer.normalize(t, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
		return t.replaceAll("[^a-z0-9]+", " ").trim();
	}

	public static double km(double lat1, double lon1, double lat2, double lon2) {
		double a = Math.toRadians(lat1);
		double b = Math.toRadians(lat2);
		double dLat = Math.sin((b - a) / 2);
		double dLon = Math.sin(Math.toRadians(lon2 - lon1) / 2);
		return 12742 * Math.asin(Math.min(1, Math.sqrt(dLat * dLat + Math.cos(a) * Math.cos(b) * dLon * dLon)));
	}
}
