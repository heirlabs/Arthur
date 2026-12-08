// spec/app/account/billing.md, "Story: Pay in the browser"; spec/app/account/plan.md, "Story: Know my plan"
import { describe, expect, it } from "vitest";
import { planDisplayName, tierDisplayName } from "../src/account/plan-names.ts";
import { accountScene } from "./fakes/account.ts";
import { plans, soldPlans } from "./fakes/cloud.ts";

const cents = (amountUsd: string) => Math.round(Number(amountUsd) * 100);

describe(`The fake clouds offer the heirOS plans as the cloud sells them (spec/app/account/billing.md, "Story: Pay in the browser"; spec/app/account/plan.md, "Story: Know my plan")`, () => {
  it("names each paid plan heirOS Family or heirOS Estate, by wire key and by stored tier", () => {
    expect([planDisplayName("plus_monthly"), planDisplayName("pro_monthly"), tierDisplayName("Plus"), tierDisplayName("Pro")])
      .toEqual(["heirOS Family", "heirOS Estate", "heirOS Family", "heirOS Estate"]);
  });

  it("offers every plan an allowance below its price, at $19 with $15 and $99 with $85", () => {
    for (const offers of [plans, soldPlans, accountScene().offers]) {
      const byKey = Object.fromEntries(offers.map((offer) => [offer.key, offer]));
      expect(offers.every((offer) => offer.allowance !== null && cents(offer.allowance.amountUsd) < offer.amountCents)).toBe(true);
      expect([byKey.plus_monthly?.name, byKey.plus_monthly?.amountCents, cents(byKey.plus_monthly?.allowance?.amountUsd ?? "0")])
        .toEqual(["heirOS Family", 1900, 1500]);
      expect([byKey.pro_monthly?.name, byKey.pro_monthly?.amountCents, cents(byKey.pro_monthly?.allowance?.amountUsd ?? "0")])
        .toEqual(["heirOS Estate", 9900, 8500]);
    }
  });
});
