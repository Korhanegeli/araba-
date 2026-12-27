package me.aap.fermata.ui.activity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import javax.xml.parsers.DocumentBuilderFactory;

public class BorealThemeTest {
	private static final int WHITE = 0xFFFFFFFF;

	private static File res(String path) {
		File f = new File("src/main/res/" + path);
		return f.exists() ? f : new File("fermata/src/main/res/" + path);
	}

	/** The colours of every style in theme_boreal.xml, by the name of the style. */
	private static Map<String, Map<String, String>> styles() throws Exception {
		Document doc = DocumentBuilderFactory.newInstance().newDocumentBuilder()
				.parse(res("values/theme_boreal.xml"));
		Map<String, Map<String, String>> styles = new HashMap<>();
		NodeList list = doc.getElementsByTagName("style");
		for (int i = 0; i < list.getLength(); i++) {
			Element style = (Element) list.item(i);
			Map<String, String> items = new HashMap<>();
			NodeList all = style.getElementsByTagName("item");
			for (int k = 0; k < all.getLength(); k++) {
				items.put(((Element) all.item(k)).getAttribute("name"), all.item(k).getTextContent());
			}
			styles.put(style.getAttribute("name").replace("AppTheme.", "").toUpperCase(java.util.Locale.ROOT),
					items);
		}
		return styles;
	}

	private static int color(Map<String, String> items, String name) {
		String value = items.get(name);
		assertNotNull(name, value);
		return (int) Long.parseLong(value.substring(1), 16);
	}

	private static double channel(int c) {
		double v = c / 255.0;
		return (v <= 0.03928) ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
	}

	private static double luminance(int rgb) {
		return 0.2126 * channel(rgb >> 16 & 0xFF) + 0.7152 * channel(rgb >> 8 & 0xFF) +
				0.0722 * channel(rgb & 0xFF);
	}

	private static double contrast(int a, int b) {
		double x = luminance(a), y = luminance(b);
		return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
	}

	private static void reads(String what, int front, int back) {
		assertTrue(what + " " + contrast(front, back), contrast(front, back) >= 4.5);
	}

	@Test
	public void everyThemeIsKnownByItsNumberAndHasAStyle() throws Exception {
		Set<Integer> ids = new HashSet<>();
		Map<String, Map<String, String>> styles = styles();
		for (BorealTheme t : BorealTheme.values()) {
			assertTrue(ids.add(t.id));
			assertSame(t, BorealTheme.of(t.id));
			if (t == BorealTheme.BOREAL) continue;
			assertTrue("old themes keep their numbers", t.id > MainActivityPrefs.THEME_MATERIAL_YOU);
			Map<String, String> items = styles.get(t.name());
			assertNotNull(t.name(), items);
			assertEquals(t.name(), t.picture != 0, items.containsKey("borealHero"));
			assertEquals(t.name(), t.button & 0xFFFFFF, color(items, "borealPrimary") & 0xFFFFFF);
		}
		assertEquals(BorealTheme.values().length - 1, styles.size());
		assertSame(BorealTheme.BOREAL, BorealTheme.of(MainActivityPrefs.THEME_DARK));
	}

	@Test
	public void wordsReadOnThePhoneInEveryTheme() throws Exception {
		for (Map.Entry<String, Map<String, String>> e : styles().entrySet()) {
			Map<String, String> s = e.getValue();
			int page = color(s, "android:colorBackground");
			int card = color(s, "colorSecondary");
			for (String word : new String[]{"android:textColorPrimary", "android:textColorSecondary",
					"android:textColorHint", "colorAccent"}) {
				reads(e.getKey() + " " + word + " page", color(s, word), page);
				reads(e.getKey() + " " + word + " card", color(s, word), card);
			}
			reads(e.getKey() + " button", color(s, "android:textColorPrimary"), color(s, "borealButton"));
			reads(e.getKey() + " chosen", color(s, "colorOnPrimarySurface"), color(s, "colorPrimarySurface"));
			reads(e.getKey() + " filled", WHITE, color(s, "borealPrimary"));
		}
	}

	@Test
	public void lightThemesStayLightOnAPhoneInNightMode() throws Exception {
		for (Map.Entry<String, Map<String, String>> e : styles().entrySet()) {
			boolean light = luminance(color(e.getValue(), "android:colorBackground")) > 0.5;
			assertEquals(e.getKey(), light ? "true" : null, e.getValue().get("android:isLightTheme"));
			assertEquals(e.getKey(), light ? "false" : null, e.getValue().get("android:forceDarkAllowed"));
		}
	}

	@Test
	public void wordsReadOnTheCarKeys() {
		for (BorealTheme t : BorealTheme.values()) {
			reads(t + " words", 0xFFF4F8F6, t.carPanel);
			reads(t + " button", WHITE, t.button);
			assertTrue(t + " chosen key", contrast(t.carAccent, t.carPanel) >= 3);
			assertTrue(t + " is dark in the car", luminance(t.carPanel) < 0.03);
		}
	}
}
