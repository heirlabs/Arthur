import { Effect, Layer } from "effect";
import type { Command } from "effect/process/ChildProcess";
import { ChildProcessSpawner, make } from "effect/process/ChildProcessSpawner";

/** A command as the program and arguments it starts, a redacted argument staying redacted. */
const described = (command: Command): string =>
  command._tag === "StandardCommand" ? [command.command, ...command.args.map(String)].join(" ") : `${described(command.left)} | ${described(command.right)}`;

/** The spawner it wraps, noting in `started` each command before it starts it. */
export const loggingSpawner = (started: Array<string>) =>
  Layer.effect(ChildProcessSpawner, Effect.gen(function* () {
    const real = yield* ChildProcessSpawner;
    return make((command) => {
      started.push(described(command));
      return real.spawn(command);
    });
  }));
