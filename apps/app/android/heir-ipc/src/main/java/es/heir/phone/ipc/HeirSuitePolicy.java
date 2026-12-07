package es.heir.phone.ipc;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Least-privilege IPC authorization policy mapping each Heir suite package to its allowed routes, slots, and capabilities. */
public final class HeirSuitePolicy {
    public static final String THIN_ACTIVITY = "es.heir.phone.thinapp.ThinAppActivity";
    private static final String OVERLAY_PACKAGE = "es.heir.phone.os.overlay";
    private static final String CONTROL_LEASE_PATH = "/api/heir/control/lease";
    private static final String NOTIFICATIONS_PATH = "/api/notifications";
    private static final byte[] CONTROL_RESUME_BODY = "{\"resumeTakeover\":true}".getBytes(StandardCharsets.UTF_8);
    private static final Set<String> READ_ONLY_SIGN_IN_METHODS = Set.of("status", "serviceInfo");
    private static final Set<String> MAIL_LEASE_SIGN_IN_METHODS = Set.of("upgradeMailLease", "cancelMailLeaseUpgrade");
    private static final Set<String> PRIV_PREFERENCE_WRITERS = Set.of(HeirIpcContract.CORE_PACKAGE, "es.heir.phone.settings");
    private static final Set<String> MAIL_LEASE_PACKAGES = Set.of(
        HeirIpcContract.CORE_PACKAGE,
        "es.heir.phone.settings",
        "es.heir.phone.inbox",
        "es.heir.phone.calendar"
    );

    /** Per-package authorization rule parsed from the suite registry. */
    public record AppRule(
        String id,
        String view,
        String surface,
        String applicationId,
        Set<String> agentRoutePrefixes,
        Set<String> cloudRoutePrefixes,
        Set<String> secureStoreSlots,
        boolean imageOnly
    ) {
        public AppRule {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(surface, "surface");
            Objects.requireNonNull(applicationId, "applicationId");
            agentRoutePrefixes = Collections.unmodifiableSet(new HashSet<>(agentRoutePrefixes));
            cloudRoutePrefixes = Collections.unmodifiableSet(new HashSet<>(cloudRoutePrefixes));
            secureStoreSlots = Collections.unmodifiableSet(new HashSet<>(secureStoreSlots));
        }
    }

    private static final HeirSuitePolicy DEFAULTS = buildDefaults();

    private final Map<String, AppRule> byPackage;
    private final Map<String, AppRule> byView;
    private final Map<String, AppRule> byId;

    private HeirSuitePolicy(Map<String, AppRule> rulesByPackage) {
        Map<String, AppRule> pkgMap = new HashMap<>(rulesByPackage);
        Map<String, AppRule> viewMap = new HashMap<>();
        Map<String, AppRule> idMap = new HashMap<>();
        for (AppRule rule : pkgMap.values()) {
            idMap.put(rule.id(), rule);
            if (rule.view() != null && !rule.view().isEmpty()) {
                viewMap.put(rule.view(), rule);
            }
        }
        this.byPackage = Collections.unmodifiableMap(pkgMap);
        this.byView = Collections.unmodifiableMap(viewMap);
        this.byId = Collections.unmodifiableMap(idMap);
    }

    /** Built-in authoritative policy matching {@code apps/app/android/suite/apps.json}. */
    public static HeirSuitePolicy defaults() {
        return DEFAULTS;
    }

    /** Parses a suite registry JSON document into an immutable policy table. */
    public static HeirSuitePolicy fromJson(String json) {
        if (json == null || json.isBlank()) throw new IllegalArgumentException("Suite policy JSON is empty");
        try {
            JSONObject root = new JSONObject(json);
            if (root.optInt("schemaVersion", -1) != 1) {
                throw new IllegalArgumentException("Unsupported suite policy schemaVersion");
            }
            JSONArray apps = root.getJSONArray("apps");
            Map<String, AppRule> rules = new HashMap<>();
            for (int index = 0; index < apps.length(); index++) {
                JSONObject item = apps.getJSONObject(index);
                String id = requireNonEmpty(item, "id");
                String applicationId = requireNonEmpty(item, "applicationId");
                String surface = requireNonEmpty(item, "surface");
                String view = item.isNull("view") ? null : item.optString("view", null);
                Set<String> agentPrefixes = stringSet(item.optJSONArray("allowedAgentRoutePrefixes"));
                Set<String> cloudPrefixes = stringSet(item.optJSONArray("allowedCloudRoutePrefixes"));
                Set<String> slots = stringSet(item.optJSONArray("allowedSecureStoreSlots"));
                boolean imageOnly = item.optBoolean("imageOnly", false);
                if (rules.containsKey(applicationId)) {
                    throw new IllegalArgumentException("Duplicate applicationId: " + applicationId);
                }
                rules.put(applicationId, new AppRule(id, view, surface, applicationId, agentPrefixes, cloudPrefixes, slots, imageOnly));
            }
            if (!rules.containsKey(HeirIpcContract.CORE_PACKAGE)) {
                throw new IllegalArgumentException("Suite policy must include " + HeirIpcContract.CORE_PACKAGE);
            }
            return new HeirSuitePolicy(rules);
        } catch (JSONException malformed) {
            throw new IllegalArgumentException("Malformed suite policy JSON", malformed);
        }
    }

    public boolean isKnownPackage(String packageName) {
        return packageName != null && byPackage.containsKey(packageName);
    }

    public AppRule ruleForPackage(String packageName) {
        return packageName == null ? null : byPackage.get(packageName);
    }

    public AppRule ruleForThinActivity(String packageName, String className) {
        AppRule rule = ruleForPackage(packageName);
        return rule != null && "app".equals(rule.surface()) && THIN_ACTIVITY.equals(className) ? rule : null;
    }

    public AppRule ruleForView(String view) {
        return view == null ? null : byView.get(view);
    }

    public AppRule ruleForId(String id) {
        return id == null ? null : byId.get(id);
    }

    public Map<String, AppRule> allRules() {
        return byPackage;
    }

    /** Whether {@code packageName} may invoke the resident agent route {@code rawPath}. */
    public boolean isAgentRouteAllowed(String packageName, String rawPath) {
        AppRule rule = ruleForPackage(packageName);
        String normalized = normalizePath(rawPath);
        return rule != null && normalized != null && matchesPrefix(normalized, rule.agentRoutePrefixes());
    }

    public boolean isAgentUnaryRequestAllowed(
        String packageName, String method, String path, byte[] inlineBody, boolean hasBodyDescriptor
    ) {
        String normalized = normalizePath(path);
        if (OVERLAY_PACKAGE.equals(packageName) && CONTROL_LEASE_PATH.equals(normalized)) {
            return isKnownPackage(packageName)
                && "POST".equals(method)
                && CONTROL_LEASE_PATH.equals(path)
                && !hasBodyDescriptor
                && Arrays.equals(CONTROL_RESUME_BODY, inlineBody);
        }
        if (OVERLAY_PACKAGE.equals(packageName) && NOTIFICATIONS_PATH.equals(normalized)) {
            return isKnownPackage(packageName)
                && "GET".equals(method)
                && !hasBodyDescriptor
                && (inlineBody == null || inlineBody.length == 0);
        }
        return isAgentRouteAllowed(packageName, path);
    }

    /** Whether {@code packageName} may invoke the Heir Cloud route {@code rawPath}. */
    public boolean isCloudRouteAllowed(String packageName, String rawPath) {
        AppRule rule = ruleForPackage(packageName);
        String normalized = normalizePath(rawPath);
        return rule != null && normalized != null && matchesPrefix(normalized, rule.cloudRoutePrefixes());
    }

    /** Whether {@code packageName} may access {@code slot} in {@code ElizaSecureStore}. */
    public boolean isSecureStoreSlotAllowed(String packageName, String slot) {
        AppRule rule = ruleForPackage(packageName);
        if (rule == null || slot == null || slot.isEmpty() || slot.length() > 256 || hasUnsafeChars(slot)) {
            return false;
        }
        for (String pattern : rule.secureStoreSlots()) {
            if ("*".equals(pattern)) return true;
            if (pattern.endsWith("*")) {
                String prefix = pattern.substring(0, pattern.length() - 1);
                if (slot.startsWith(prefix) && slot.length() > prefix.length()) return true;
            } else if (pattern.equals(slot)) {
                return true;
            }
        }
        return false;
    }

    /** Whether {@code packageName} may execute agent lifecycle commands (start, stop, restart, recovery). */
    public boolean isLifecycleCommandAllowed(String packageName) {
        return packageName != null && PRIV_PREFERENCE_WRITERS.contains(packageName);
    }

    /** Whether {@code packageName} may update the agent's Google consent preferences. */
    public boolean isGoogleConsentAllowed(String packageName) {
        return packageName != null && PRIV_PREFERENCE_WRITERS.contains(packageName);
    }

    /** Whether {@code packageName} may read the currently active foreground app context snapshot. */
    public boolean isActiveContextReadAllowed(String packageName) {
        return HeirIpcContract.CORE_PACKAGE.equals(packageName);
    }

    public boolean isLegacyMessagesDraftPresenceAllowed(String packageName, String method) {
        AppRule messages = ruleForId("messages");
        return HeirIpcContract.LEGACY_MESSAGES_DRAFT_PRESENCE.equals(method)
            && messages != null && "app".equals(messages.surface()) && messages.applicationId().equals(packageName);
    }

    /** Whether {@code packageName} may invoke the named {@code ElizaSignIn} broker method. */
    public boolean isSignInMethodAllowed(String packageName, String method) {
        if (!isKnownPackage(packageName) || method == null || method.isEmpty()) return false;
        if (PRIV_PREFERENCE_WRITERS.contains(packageName)) return true;
        if (READ_ONLY_SIGN_IN_METHODS.contains(method)) return true;
        return MAIL_LEASE_SIGN_IN_METHODS.contains(method) && MAIL_LEASE_PACKAGES.contains(packageName);
    }

    /** Whether {@code packageName} may write or remove {@code key} in {@code HeirPreferencesProvider}. */
    public boolean isSharedPreferenceWriteAllowed(String packageName, String key) {
        if (!isKnownPackage(packageName) || !HeirIpcContract.isSharedPreferenceKey(key)) return false;
        if (HeirIpcContract.KEY_INSTALL.equals(key)) return HeirIpcContract.CORE_PACKAGE.equals(packageName);
        return PRIV_PREFERENCE_WRITERS.contains(packageName);
    }

    /** Validates and strips query from a request path, rejecting traversal, fragments, encoded delimiters, or control characters anywhere in {@code rawPath}. */
    public static String normalizePath(String rawPath) {
        if (rawPath == null || rawPath.isEmpty() || rawPath.length() > 2048 || hasUnsafeChars(rawPath)) return null;
        if (rawPath.indexOf('#') >= 0) return null;
        int query = rawPath.indexOf('?');
        String path = query >= 0 ? rawPath.substring(0, query) : rawPath;
        if (!isSafeRawPath(path)) return null;
        String decoded = path;
        for (int pass = 0; pass < 3; pass++) {
            String next = decodePathPercentPass(decoded, pass == 0);
            if (next == null || !hasSafeSegments(next)) return null;
            if (next.equals(decoded)) return path;
            decoded = next;
        }
        return containsPercentHexPair(decoded) ? null : path;
    }

    private static boolean isSafeRawPath(String path) {
        if (!path.startsWith("/") || path.contains("\\") || path.contains("//") || path.indexOf(';') >= 0) {
            return false;
        }
        for (int index = 0; index < path.length(); index++) {
            char ch = path.charAt(index);
            if (ch <= 0x20 || ch == 0x7f) return false;
        }
        return hasSafeSegments(path);
    }

    private static boolean hasSafeSegments(String path) {
        if (path.contains("\\") || path.contains("//") || path.indexOf(';') >= 0
            || path.indexOf('?') >= 0 || path.indexOf('#') >= 0) {
            return false;
        }
        for (String segment : path.split("/")) {
            if (".".equals(segment) || "..".equals(segment)) return false;
        }
        return true;
    }

    private static String decodePathPercentPass(String input, boolean strictSyntax) {
        int len = input.length();
        StringBuilder out = null;
        for (int index = 0; index < len; index++) {
            char ch = input.charAt(index);
            if (ch != '%') {
                if (out != null) out.append(ch);
                continue;
            }
            int hi = index + 1 < len ? hexDigit(input.charAt(index + 1)) : -1;
            int lo = index + 2 < len ? hexDigit(input.charAt(index + 2)) : -1;
            if (hi < 0 || lo < 0) {
                if (strictSyntax) return null;
                if (out != null) out.append(ch);
                continue;
            }
            int decodedByte = (hi << 4) | lo;
            if (decodedByte < 0x20 || decodedByte == 0x7f
                || decodedByte == '/' || decodedByte == '\\'
                || decodedByte == '?' || decodedByte == '#' || decodedByte == ';') {
                return null;
            }
            if (out == null) {
                out = new StringBuilder(len);
                out.append(input, 0, index);
            }
            out.append((char) decodedByte);
            index += 2;
        }
        return out == null ? input : out.toString();
    }

    private static boolean containsPercentHexPair(String value) {
        for (int index = 0; index + 2 < value.length(); index++) {
            if (value.charAt(index) == '%'
                && hexDigit(value.charAt(index + 1)) >= 0
                && hexDigit(value.charAt(index + 2)) >= 0) {
                return true;
            }
        }
        return false;
    }

    private static int hexDigit(char ch) {
        if (ch >= '0' && ch <= '9') return ch - '0';
        if (ch >= 'a' && ch <= 'f') return ch - 'a' + 10;
        if (ch >= 'A' && ch <= 'F') return ch - 'A' + 10;
        return -1;
    }

    private static boolean matchesPrefix(String normalizedPath, Set<String> prefixes) {
        for (String prefix : prefixes) {
            if ("*".equals(prefix)) return true;
            if (prefix.endsWith("/")) {
                if (normalizedPath.startsWith(prefix)) return true;
            } else if (normalizedPath.equals(prefix) || normalizedPath.startsWith(prefix + "/")) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasUnsafeChars(String value) {
        for (int index = 0; index < value.length(); index++) {
            char ch = value.charAt(index);
            if (ch < 0x20 || ch == 0x7f) return true;
        }
        return false;
    }

    private static String requireNonEmpty(JSONObject obj, String key) throws JSONException {
        String value = obj.getString(key);
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing required field: " + key);
        return value;
    }

    private static Set<String> stringSet(JSONArray array) throws JSONException {
        if (array == null) return Set.of();
        Set<String> result = new HashSet<>();
        for (int index = 0; index < array.length(); index++) {
            result.add(array.getString(index));
        }
        return result;
    }

    private static HeirSuitePolicy buildDefaults() {
        Map<String, AppRule> rules = new HashMap<>();
        put(rules, "core", null, "overlay", HeirIpcContract.CORE_PACKAGE,
            Set.of("*"), Set.of("*"), Set.of("*"), false);
        put(rules, "phone", "Phone", "app", "es.heir.phone.phone",
            Set.of("/api/health", "/api/status", "/api/views/", "/api/client-devices/"), Set.of(), Set.of(), true);
        put(rules, "messages", "Messages", "app", "es.heir.phone.messages",
            Set.of("/api/health", "/api/status", "/api/messages/reply-draft", "/api/views/", "/api/client-devices/"),
            Set.of(), Set.of("sms-draft:v2:*", "sms-outgoing:v2:device"), true);
        put(rules, "contacts", "Contacts", "app", "es.heir.phone.contacts",
            Set.of("/api/health", "/api/status", "/api/views/", "/api/client-devices/"), Set.of(), Set.of(), true);
        put(rules, "browser", "Browser", "app", "es.heir.phone.browser",
            Set.of("/api/health", "/api/status", "/api/auth/me", "/api/views/", "/api/client-devices/"), Set.of(), Set.of(), false);
        put(rules, "inbox", "Inbox", "app", "es.heir.phone.inbox",
            Set.of("/api/health", "/api/status", "/api/views/", "/api/client-devices/"),
            Set.of("/api/v1/user", "/api/v1/eliza/google/status", "/api/v1/eliza/google/accounts", "/api/v1/eliza/google/connect/initiate", "/api/v1/eliza/google/disconnect", "/api/v1/eliza/google/gmail/"),
            Set.of("inbox-saved-bodies"), false);
        put(rules, "telegram", "Telegram", "app", "es.heir.phone.telegram",
            Set.of("/api/health", "/api/status", "/api/messages/reply-draft", "/api/telegram/account/", "/api/views/", "/api/client-devices/"), Set.of(), Set.of("messaging-sessions:telegram:v2"), false);
        put(rules, "slack", "Slack", "app", "es.heir.phone.slack",
            Set.of("/api/health", "/api/status", "/api/messages/reply-draft", "/api/slack/", "/api/views/", "/api/client-devices/"), Set.of(), Set.of("messaging-sessions:slack:v2"), false);
        put(rules, "calendar", "Calendar", "app", "es.heir.phone.calendar",
            Set.of("/api/health", "/api/status", "/api/auth/me", "/api/lifeops/calendar", "/api/approvals", "/api/notes/", "/api/views/", "/api/client-devices/"),
            Set.of("/api/v1/user", "/api/v1/eliza/google/status", "/api/v1/eliza/google/accounts", "/api/v1/eliza/google/calendar/"), Set.of(), false);
        put(rules, "clock", "Clock", "app", "es.heir.phone.clock",
            Set.of("/api/health", "/api/status", "/api/heir/clock", "/api/views/", "/api/client-devices/"), Set.of(), Set.of(), false);
        put(rules, "reminders", "Reminders", "app", "es.heir.phone.reminders",
            Set.of("/api/health", "/api/status", "/api/heir/reminders", "/api/scheduled-tasks", "/api/views/", "/api/client-devices/"), Set.of(), Set.of(), false);
        put(rules, "camera", "Camera", "app", "es.heir.phone.camera",
            Set.of("/api/health", "/api/status", "/api/views/", "/api/client-devices/"), Set.of(), Set.of(), false);
        put(rules, "photos", "Photos", "app", "es.heir.phone.photos",
            Set.of("/api/health", "/api/status", "/api/views/", "/api/client-devices/"), Set.of(), Set.of(), false);
        put(rules, "maps", "Maps", "app", "es.heir.phone.maps",
            Set.of("/api/health", "/api/status", "/api/views/", "/api/client-devices/"),
            Set.of("/api/v1/user", "/api/v1/maps/"), Set.of(), false);
        put(rules, "notes", "Notes", "app", "es.heir.phone.notes",
            Set.of("/api/health", "/api/status", "/api/auth/me", "/api/notes/", "/api/heir/notes/", "/api/views/", "/api/client-devices/"),
            Set.of(), Set.of("notes-draft:*", "notes-folders:*"), false);
        put(rules, "files", "Files", "app", "es.heir.phone.files",
            Set.of("/api/health", "/api/status", "/api/notes/", "/api/views/", "/api/client-devices/"), Set.of(), Set.of(), false);
        put(rules, "workflows", "Workflows", "app", "es.heir.phone.workflows",
            Set.of("/api/health", "/api/status", "/api/auth/me", "/api/workflow/", "/api/triggers", "/api/scheduled-tasks", "/api/notifications", "/api/approvals", "/api/notes/", "/api/lifeops/calendar", "/api/heir/reminders", "/api/views/", "/api/client-devices/"),
            Set.of(), Set.of(), false);
        put(rules, "wallet", "Wallet", "app", "es.heir.phone.wallet",
            Set.of("/api/health", "/api/status", "/api/wallet", "/api/approvals", "/api/views/", "/api/client-devices/"), Set.of(), Set.of(), false);
        put(rules, "settings", "Settings", "app", "es.heir.phone.settings",
            Set.of("/api/health", "/api/status", "/api/auth/me", "/api/approvals", "/api/notifications", "/api/conversations", "/api/agents", "/api/turns/", "/api/lifeops/calendar", "/api/heir/local-llm", "/api/views/", "/api/client-devices/"),
            Set.of("/api/v1/user", "/api/v1/referrals", "/api/v1/subscriptions/", "/api/v1/subscription/", "/api/v1/billing/", "/api/v1/eliza/google/"),
            Set.of(), false);
        put(rules, "native_assistant", null, "native", "es.heir.phone.native.assistant",
            Set.of("/api/health", "/api/status", "/api/conversations", "/api/chat", "/api/heir/control/state", "/api/heir/notifications/status"), Set.of(), Set.of(), false);
        put(rules, "native_phone", null, "native", "es.heir.phone.native.phone",
            Set.of("/api/health", "/api/status", "/api/views/phone/lookup"), Set.of(), Set.of(), false);
        put(rules, "native_messages", null, "native", "es.heir.phone.native.messages",
            Set.of("/api/health", "/api/status"), Set.of(), Set.of(), false);
        put(rules, "native_notes", null, "native", "es.heir.phone.native.notes",
            Set.of("/api/health", "/api/status", "/api/notes/ask"), Set.of(), Set.of(), false);
        put(rules, "os_overlay", null, "native", OVERLAY_PACKAGE,
            Set.of("/api/health", "/api/status", "/api/conversations", "/api/chat", "/api/heir/control/state", "/api/heir/control/stop", "/api/heir/notifications/status"), Set.of(), Set.of(), false);
        put(rules, "os_settings", null, "native", "es.heir.phone.os.settings",
            Set.of("/api/health", "/api/status"), Set.of(), Set.of(), false);
        return new HeirSuitePolicy(rules);
    }

    private static void put(
        Map<String, AppRule> map,
        String id,
        String view,
        String surface,
        String applicationId,
        Set<String> agent,
        Set<String> cloud,
        Set<String> slots,
        boolean imageOnly
    ) {
        map.put(applicationId, new AppRule(id, view, surface, applicationId, agent, cloud, slots, imageOnly));
    }
}
