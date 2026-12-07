// spec/app/browser/reading.md, "Story: Ask Heir about the page"
package es.heir.phone.browser;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

public final class HeirPageContextTest {
 @Test public void theAgentSeesOnlyAPublicHttpsAddressAndAOneLineTitle() throws Exception {
  assertEquals("https://Example.com/a/b?q=1", HeirPageContext.address("https://Example.com/a/b?q=1#frag"));
  assertEquals("https://example.com/", HeirPageContext.address("HTTPS://example.com/"));
  for (String refused : new String[] {"http://example.com/", "https://user:pass@example.com/", "javascript:alert(1)", "file:///etc/passwd", "about:blank", "", null, "https://example.com/" + "a".repeat(2100)})
   assertNull(String.valueOf(refused), HeirPageContext.address(refused));
  assertEquals("https://accounts.example", HeirPageContext.origin("https://accounts.example/signin/reset-token?token=abc#x"));
  assertEquals("Two lines here", HeirPageContext.title("  Two\nlines\u0007 here "));
  assertEquals("", HeirPageContext.title(null));
  assertEquals(300, HeirPageContext.title("t".repeat(400)).length());
 }

 @Test public void onlyAWellFormedReadOfThePageIsAccepted() throws Exception {
  JSONObject read = HeirPageContext.accept(new JSONObject("{\"text\":\"# Story\\nBody\",\"truncated\":false,\"selection\":\"Body\",\"links\":[{\"text\":\"More\",\"url\":\"https://example.com/more\"}]}"));
  assertNotNull(read);
  assertEquals("# Story\nBody", read.getString("text"));
  assertEquals("https://example.com/more", read.getJSONArray("links").getJSONObject(0).getString("url"));
  assertEquals("{\"withheld\":\"sensitive-page\"}", HeirPageContext.accept(new JSONObject("{\"withheld\":\"sensitive-page\"}")).toString());
  String[] refused = {
   "{\"text\":\"x\",\"truncated\":false,\"cookies\":\"a=b\"}",
   "{\"text\":\"x\"}",
   "{\"text\":7,\"truncated\":false}",
   "{\"text\":\"" + "a".repeat(6001) + "\",\"truncated\":true}",
   "{\"withheld\":\"private\"}",
   "{\"withheld\":\"sensitive-page\",\"text\":\"x\"}",
   "{\"text\":\"x\",\"truncated\":false,\"selection\":\"\"}",
   "{\"text\":\"x\",\"truncated\":false,\"links\":[{\"text\":\"a\",\"url\":\"http://example.com/\"}]}",
   "{\"text\":\"x\",\"truncated\":false,\"links\":[{\"text\":\"a\",\"url\":\"https://example.com/#x\"}]}",
   "{\"text\":\"x\",\"truncated\":false,\"links\":[{\"text\":\" \",\"url\":\"https://example.com/\"}]}",
   "{\"text\":\"x\",\"truncated\":false,\"links\":[{\"text\":\"a\",\"url\":\"https://example.com/\",\"title\":\"b\"}]}",
  };
  for (String value : refused) assertNull(value.substring(0, Math.min(60, value.length())), HeirPageContext.accept(new JSONObject(value)));
  JSONArray many = new JSONArray();
  for (int i = 0; i < 21; i++) many.put(new JSONObject().put("text", "l").put("url", "https://example.com/" + i));
  assertNull(HeirPageContext.accept(new JSONObject().put("text", "x").put("truncated", false).put("links", many)));
  assertNull(HeirPageContext.accept("not an object"));
  assertNull(HeirPageContext.accept(null));
 }

 @Test public void onlyAReadWithVisibleTextSelectionOrLinksCountsAsReadable() throws Exception {
  assertTrue(HeirPageContext.hasReadableContent(HeirPageContext.accept(new JSONObject("{\"text\":\"Headline\",\"truncated\":false}"))));
  assertTrue(HeirPageContext.hasReadableContent(HeirPageContext.accept(new JSONObject("{\"text\":\"\",\"truncated\":false,\"selection\":\"Picked\"}"))));
  assertTrue(HeirPageContext.hasReadableContent(HeirPageContext.accept(new JSONObject("{\"text\":\"\",\"truncated\":false,\"links\":[{\"text\":\"Story\",\"url\":\"https://example.com/story\"}]}"))));
  assertFalse(HeirPageContext.hasReadableContent(HeirPageContext.accept(new JSONObject("{\"text\":\"\",\"truncated\":false}"))));
  assertFalse(HeirPageContext.hasReadableContent(HeirPageContext.accept(new JSONObject("{\"text\":\"   \\n\\t \",\"truncated\":false}"))));
  assertFalse(HeirPageContext.hasReadableContent(HeirPageContext.accept(new JSONObject("{\"withheld\":\"sensitive-page\"}"))));
  assertFalse(HeirPageContext.hasReadableContent(HeirPageContext.accept(new JSONObject("{\"withheld\":\"unreadable\"}"))));
  assertFalse(HeirPageContext.hasReadableContent(null));
 }

 @Test public void extractionScriptChecksMissingRootBeforeQueryingArticles() {
  int rootGuard = HeirPageContext.SCRIPT.indexOf("if(!root)return {withheld:'unreadable'};");
  int articleQuery = HeirPageContext.SCRIPT.indexOf("root.querySelectorAll('article')");
  assertTrue("missing root guard", rootGuard >= 0);
  assertTrue("missing article query", articleQuery >= 0);
  assertTrue("root guard must run before root.querySelectorAll", rootGuard < articleQuery);
 }
}
