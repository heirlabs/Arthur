import type { Area } from "../runtime/ui.tsx";
import availability, { AvailabilityReview } from "./availability.tsx";

/** Inline calendar availability review inside Ask Arthur (areas.ts), sharing the availability sheet's machine. */
export default {
  open(heir) {
    return <AvailabilityReview runtime={availability.runtime(heir)} placement="inline" />;
  },
} satisfies Area;
