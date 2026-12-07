import { Layer } from "effect";
import { area } from "../runtime/ui.tsx";
import { UpdateHolding } from "./Holding.tsx";

/** "Updating Heir…" over every view: the page machine is resident. */
export default area(Layer.empty, UpdateHolding);
