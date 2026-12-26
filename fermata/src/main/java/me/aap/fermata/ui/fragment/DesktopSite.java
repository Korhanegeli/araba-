package me.aap.fermata.ui.fragment;

/** A web page that can be shown in its computer version, the switch every phone browser has. */
public interface DesktopSite {
	boolean hasDesktopSite();

	boolean isDesktopSite();

	void setDesktopSite(boolean desktop);
}
