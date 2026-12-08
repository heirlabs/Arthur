// spec/app/account/billing.md, "Story: Pay in the browser"; spec/app/account/plan.md, "Story: Know my plan"
/** What a person sees for each paid plan. The wire keys and the stored Plus and Pro tiers do not change. */
export const planDisplayNames = { plus_monthly: "heirOS Family", pro_monthly: "heirOS Estate" } as const;

export type PlanDisplayName = (typeof planDisplayNames)[keyof typeof planDisplayNames];

/** The display name of a paid plan by its wire key. @throws {never} */
export function planDisplayName(key: keyof typeof planDisplayNames): PlanDisplayName {
  return planDisplayNames[key];
}

/** The display name of a stored tier: Pro is heirOS Estate and Plus is heirOS Family. @throws {never} */
export function tierDisplayName(tier: "Plus" | "Pro"): PlanDisplayName {
  return planDisplayName(tier === "Pro" ? "pro_monthly" : "plus_monthly");
}

/** The Free plan is listed after the paid plans: it has no price, no allowance and nothing to check out. */
export const freePlan = { name: "Free", detail: "Included with every account" } as const;

/** The paid plans of a plan list, without Free, which Cloud lists last with no price to sort by. @throws {never} */
export function paidOffers<T extends { readonly key: string }>(offers: ReadonlyArray<T>): Array<Exclude<T, { readonly key: "free" }>> {
  return offers.filter((offer): offer is Exclude<T, { readonly key: "free" }> => offer.key !== "free");
}
