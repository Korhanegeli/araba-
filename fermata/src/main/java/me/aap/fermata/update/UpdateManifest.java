package me.aap.fermata.update;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** A release is installable only when its manifest matches a public GitHub APK asset. */
public record UpdateManifest(int versionCode, String versionName, String packageId,
                             String sha256, String apkUrl, long size) {
    public static final String REPOSITORY = "yazilimvar-design/araba-";
    /** Full releases published from tags with this prefix are offered as updates. */
    public static final String TAG_PREFIX = "boreal-final-";
    /**
     * The versions handed to the owner by the "publish" run of the workflow. They are marked as
     * prereleases on GitHub, but only exist when that run was started on purpose and passed all tests.
     */
    private static final String BUILD = "boreal-[0-9.]+-build[0-9]+";
    public static final String MANIFEST_ASSET = "update-boreal.json";
    public static final String APK_ASSET = "Boreal-universal.apk";

    private static boolean isOffered(JSONObject release) {
        String tag = release.optString("tag_name");
        if (release.optBoolean("draft")) return false;
        return tag.matches(BUILD) || (!release.optBoolean("prerelease") && tag.startsWith(TAG_PREFIX));
    }

    private static boolean isUnpublished(JSONObject release) {
        return release.optBoolean("draft") ||
                (release.optBoolean("prerelease") && !release.optString("tag_name").matches(BUILD));
    }

    /** The first Boreal version for the owner in GitHub's newest-first release list, or null. */
    public static JSONObject newestFinalRelease(JSONArray releases) {
        for (int i = 0; i < releases.length(); i++) {
            JSONObject release = releases.optJSONObject(i);
            if (release != null && isOffered(release)) return release;
        }
        return null;
    }

    /**
     * The same answer from the public feed of the releases page. GitHub's API only answers 60 times an
     * hour per address, and a mobile network lets many phones share one address. The feed does not say
     * what is a prerelease, so only the handed over versions are taken from it, the highest number first.
     */
    public static JSONObject newestInFeed(String feed) throws JSONException {
        var link = java.util.regex.Pattern.compile("/releases/tag/(boreal-[0-9.]+-build([0-9]{1,9}))\"").matcher(feed);
        String newest = null;
        int build = -1;
        while (link.find()) {
            int number = Integer.parseInt(link.group(2));
            if (number <= build) continue;
            build = number;
            newest = link.group(1);
        }
        if (newest == null) return null;
        JSONArray assets = new JSONArray();
        for (String name : new String[]{APK_ASSET, MANIFEST_ASSET})
            assets.put(new JSONObject().put("name", name).put("state", "uploaded").put("browser_download_url",
                    "https://github.com/" + REPOSITORY + "/releases/download/" + newest + "/" + name));
        return new JSONObject().put("tag_name", newest).put("prerelease", true).put("assets", assets);
    }

    public static String assetUrl(JSONObject release, String name) throws JSONException {
        if (isUnpublished(release))
            throw new JSONException("Unpublished release");
        String tag = release.getString("tag_name");
        if (!tag.matches("[A-Za-z0-9._-]+")) throw new JSONException("Invalid release tag");
        String expected = "https://github.com/" + REPOSITORY + "/releases/download/" + tag + "/" + name;
        JSONArray assets = release.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            if (name.equals(asset.getString("name")) && "uploaded".equals(asset.getString("state")) &&
                    expected.equals(asset.getString("browser_download_url"))) return expected;
        }
        throw new JSONException("Missing release asset: " + name);
    }

    public static String repositoryAssetUrl(JSONObject release, String name) throws JSONException {
        if (isUnpublished(release))
            throw new JSONException("Unpublished release");
        String tag = release.getString("tag_name");
        if (!tag.matches("[A-Za-z0-9._-]+")) throw new JSONException("Invalid release tag");
        if (MANIFEST_ASSET.equals(name))
            return "https://raw.githubusercontent.com/" + REPOSITORY + "/" + tag + "/distribution/" + name;
        if (APK_ASSET.equals(name))
            return "https://media.githubusercontent.com/media/" + REPOSITORY + "/" + tag + "/distribution/" + name;
        throw new JSONException("Unknown repository asset");
    }

    public static UpdateManifest parse(JSONObject release, JSONObject manifest, String installedId,
                                       int sdk) throws JSONException {
        int version = manifest.getInt("versionCode");
        String name = manifest.getString("versionName");
        String id = manifest.getString("packageId");
        String hash = manifest.getString("sha256");
        long size = manifest.getLong("size");
        if (version <= 0 || name.isBlank() || !id.equals(installedId) ||
                !hash.matches("[a-fA-F0-9]{64}") || size <= 0 || size > 512L * 1024 * 1024 ||
                manifest.getInt("minSdkVersion") > sdk ||
                !APK_ASSET.equals(manifest.getString("apkAsset")))
            throw new JSONException("Incompatible update manifest");
        String channel = manifest.optString("distribution", "release");
        String address;
        if ("repository-lfs".equals(channel)) address = repositoryAssetUrl(release, APK_ASSET);
        else if ("release".equals(channel)) address = assetUrl(release, APK_ASSET);
        else throw new JSONException("Unknown update distribution");
        return new UpdateManifest(version, name, id, hash, address, size);
    }
}
