// Real Stripe price and product ids belong in the operator's private profile copy
// (apps/cloud/heir-cloud.env.example), never in a tracked file.
import { execFileSync } from "node:child_process";
import fs from "node:fs";
import path from "node:path";
import { describe, expect, it } from "vitest";

const REPO_ROOT = path.resolve(import.meta.dirname, "..");

// Any long suffix counts as Stripe-issued, whatever its mix of letters and digits, unless it
// spells a placeholder (for example price_heirOSFamilyMonthly). The words are the ones the
// operator's deploy refuses as placeholders, so the two checks agree on what is real.
const ID = /\b(?:price|prod)_[A-Za-z0-9]{14,}\b/g;
const PLACEHOLDER = /heir|example|placeholder|changeme|replace|your|todo|fixme|xxx/i;
const issued = (id: string) => !PLACEHOLDER.test(id.slice(id.indexOf("_") + 1));

// Recorded Stripe test-mode responses the emulator replays. Allowed only while every
// object in the file says livemode false.
const CAPTURES = "emulators/captures/stripe/";
const testModeCapture = (file: string, text: string) =>
  file.startsWith(CAPTURES) && /"livemode":\s*false/.test(text) && !/"livemode":\s*true/.test(text);

function trackedText(): ReadonlyArray<{ file: string; text: string }> {
  const files = execFileSync("git", ["ls-files", "-z"], { cwd: REPO_ROOT, encoding: "utf8" }).split("\0").filter(Boolean);
  return files.flatMap((file) => {
    const full = path.join(REPO_ROOT, file);
    if (!fs.existsSync(full) || !fs.statSync(full).isFile()) return [];
    const bytes = fs.readFileSync(full);
    if (bytes.includes(0)) return [];
    return [{ file, text: bytes.toString("utf8") }];
  });
}

export function committedStripeIds(entries: ReadonlyArray<{ file: string; text: string }>): string[] {
  const found: string[] = [];
  for (const { file, text } of entries) {
    if (testModeCapture(file, text)) continue;
    for (const match of text.matchAll(ID)) if (issued(match[0])) found.push(`${file}: ${match[0].slice(0, match[0].indexOf("_") + 1)}…`);
  }
  return found;
}

describe("No tracked file carries a Stripe-issued price or product id", () => {
  it("finds a Stripe-issued id, and passes placeholders and test-mode captures", () => {
    const made = (kind: string) => `${kind}_${"1Ab".repeat(8)}`;
    expect(committedStripeIds([
      { file: "apps/cloud/profile/staging.json", text: `"priceId": "${made("price")}", "productId": "${made("prod")}"` },
      { file: "apps/cloud/profile/candidate.example.json", text: `"priceId": "price_heirOSFamilyMonthly", "productId": "prod_heirOSFamily"` },
      { file: `${CAPTURES}prices-list.json`, text: `{ "id": "${made("price")}", "livemode": false }` },
      { file: `${CAPTURES}live.json`, text: `{ "id": "${made("price")}", "livemode": true }` },
    ])).toEqual([
      "apps/cloud/profile/staging.json: price_…",
      "apps/cloud/profile/staging.json: prod_…",
      `${CAPTURES}live.json: price_…`,
    ]);
  });

  it("finds an issued id whatever its letters and digits, and passes every placeholder spelling", () => {
    expect(committedStripeIds([
      { file: "a.json", text: `"price_${"AbCdEfGhIjKlMnOpQrStUvWx"}"` },
      { file: "b.json", text: `"prod_${"1a2b3c4d5e6f7g"}"` },
      { file: "c.json", text: `"price_${"abcdefghijklmnopqrstuvwx"}"` },
      { file: "d.json", text: `"price_ExamplePriceMonthly" "prod_YourProductIdHere" "price_REPLACEwithRealId" "price_changemeLater123" "prod_TODOfillThisInLater" "price_FIXMEsetBeforeDeploy" "price_xxxxxxxxxxxxxxxx" "price_PlaceholderEstate1"` },
      { file: "e.json", text: `"price_short1A"` },
    ])).toEqual(["a.json: price_…", "b.json: prod_…", "c.json: price_…"]);
  });

  it("holds for every tracked file", () => {
    expect(committedStripeIds(trackedText())).toEqual([]);
  });
});
